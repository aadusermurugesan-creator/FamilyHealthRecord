package com.tsi.kidsmed.data;

import com.tsi.kidsmed.logic.Failure;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.DocumentsContract;

import com.tsi.kidsmed.logic.BackupArchive;
import com.tsi.kidsmed.logic.BackupCrypto;
import com.tsi.kidsmed.logic.Files;
import com.tsi.kidsmed.logic.Schema;
import com.tsi.kidsmed.logic.SwapTransaction;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PushbackInputStream;

/** Export to and restore from a zip chosen in the system file picker. Run off the main thread. */
public final class BackupService {
    private BackupService() { }

    /** Held for a whole backup or restore, so that one never sees the other half done. */
    static final Object OPERATION = new Object();

    /** Always writes a password-protected backup. */
    public static void export(Context context, Uri target, char[] password) throws IOException {
        boolean done = false;
        boolean opened = false;
        try {
            synchronized (OPERATION) {
                File copy = copyDatabase(context);
                try {
                    OutputStream out = openForWrite(context, target);
                    opened = true;
                    try {
                        BackupCrypto.Encryptor sealed = BackupCrypto.encrypt(out, password);
                        BackupArchive.write(copy, PhotoStore.directory(context), sealed,
                                PhotoStore.opener(context));
                        sealed.finish();
                    } finally {
                        out.close();
                    }
                } finally {
                    copy.delete();
                }
            }
            done = true;
        } finally {
            if (!done) {
                // Until the file is opened it may still be an earlier, good backup.
                if (opened) {
                    discard(context, target);
                } else {
                    abandon(context, target);
                }
            }
        }
    }

    /** A consistent copy of the database in the cache folder. The caller deletes it. */
    static File copyDatabase(Context context) throws IOException {
        File copy = new File(context.getCacheDir(), "export.db");
        // Hold the lock only while copying the database.
        synchronized (Db.LOCK) {
            SQLiteDatabase db = Db.open(context);
            // An exclusive transaction guarantees that the file is not changing.
            db.beginTransaction();
            try {
                Files.copy(context.getDatabasePath(Db.NAME), copy);
            } finally {
                db.endTransaction();
            }
        }
        return copy;
    }

    /**
     * Unpacks and checks the whole backup first; existing data is replaced only afterwards,
     * and is put back if the replacement fails.
     */
    public static void restore(Context context, Uri source, char[] password)
            throws IOException {
        synchronized (OPERATION) {
            replaceData(context, source, password);
        }
    }

    private static void replaceData(Context context, Uri source, char[] password)
            throws IOException {
        File staging = new File(context.getFilesDir(), "restore_staging");
        Files.delete(staging);
        File stagedPhotos = new File(staging, "photos");
        File stagedDb = new File(staging, BackupArchive.DB_ENTRY);
        if (!stagedPhotos.mkdirs()) {
            throw new Failure(Failure.Reason.RESTORE_FOLDER);
        }
        try {
            PushbackInputStream file = open(context, source);
            try {
                InputStream in = file;
                // Backups made before 4.0 are plain zip files and need no password.
                if (BackupCrypto.isEncrypted(file)) {
                    if (password == null || password.length == 0) {
                        throw new Failure(Failure.Reason.NEEDS_PASSWORD);
                    }
                    in = BackupCrypto.decrypt(file, password);
                }
                long room = context.getFilesDir().getUsableSpace() * 9 / 10;
                BackupArchive.extract(in, stagedDb, stagedPhotos,
                        Math.min(room, BackupArchive.MAX_TOTAL_BYTES));
            } finally {
                file.close();
            }
            check(stagedDb);
            // The photos in a backup are plain; this phone keeps them encrypted with its own key.
            // A failure here (for example no usable Keystore) stops before any data is replaced.
            byte[] photoKey;
            boolean keyReplaced = false;
            try {
                photoKey = PhotoKey.get(context);
            } catch (Failure e) {
                if (e.reason != Failure.Reason.PHOTO_KEY_LOST) {
                    throw e;
                }
                // The key of this phone is gone, so its photos cannot be opened. A backup is the
                // way back, so it gets a new key, which is used only once the restore is done.
                photoKey = PhotoKey.prepareReplacement(context);
                keyReplaced = true;
            }
            PhotoStore.encryptRestored(context, stagedPhotos, photoKey);
            synchronized (Db.LOCK) {
                Db.open(context); // make sure the live database exists
                PhotoStore.directory(context);
                Db.closeShared();
                File live = context.getDatabasePath(Db.NAME);
                new File(live.getPath() + "-journal").delete();
                new File(live.getPath() + "-wal").delete();
                new File(live.getPath() + "-shm").delete();
                transaction(context).swap(stagedDb, stagedPhotos);
            }
            if (keyReplaced) {
                PhotoKey.adopt(context);
            }
        } finally {
            Files.delete(staging);
        }
    }

    public static boolean needsPassword(Context context, Uri source) throws IOException {
        PushbackInputStream in = open(context, source);
        try {
            return BackupCrypto.isEncrypted(in);
        } finally {
            in.close();
        }
    }

    /**
     * Removes a file that was created for a backup which then could not be made. A file with
     * content is kept: the user may have picked an earlier backup.
     */
    public static void abandon(Context context, Uri target) {
        try {
            InputStream in = context.getContentResolver().openInputStream(target);
            if (in == null) {
                return;
            }
            try {
                if (in.read() != -1) {
                    return;
                }
            } finally {
                in.close();
            }
        } catch (IOException | RuntimeException e) {
            return;
        }
        discard(context, target);
    }

    private static PushbackInputStream open(Context context, Uri source) throws IOException {
        InputStream in = context.getContentResolver().openInputStream(source);
        if (in == null) {
            throw new Failure(Failure.Reason.CANNOT_OPEN_BACKUP);
        }
        return new PushbackInputStream(in, 16);
    }

    /** Called at app start to undo a restore that was interrupted. */
    public static void recoverInterruptedRestore(Context context) {
        synchronized (Db.LOCK) {
            try {
                transaction(context).recover();
            } catch (IOException e) {
                // Do not start on half-restored data; the next launch retries the recovery.
                throw new IllegalStateException("Could not recover data after a restore", e);
            }
            Files.delete(new File(context.getFilesDir(), "restore_staging"));
        }
    }

    private static SwapTransaction transaction(Context context) {
        File database = context.getDatabasePath(Db.NAME);
        database.getParentFile().mkdirs();
        return new SwapTransaction(new File(context.getFilesDir(), "restore.inprogress"),
                database, new File(context.getFilesDir(), "photos"));
    }

    /**
     * Rejects a damaged database or an unknown version, and upgrades an older backup while it is
     * still in the staging folder, so the live data is never touched by a failed upgrade.
     */
    private static void check(File file) throws IOException {
        IOException invalid = new Failure(Failure.Reason.BAD_DATABASE);
        try {
            SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null,
                    SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            try {
                db.disableWriteAheadLogging();
                int version = db.getVersion();
                if (version < 1 || version > Db.VERSION
                        || !"ok".equalsIgnoreCase(single(db, "PRAGMA integrity_check"))) {
                    throw invalid;
                }
                requireColumns(db, version);
                if (version < Db.VERSION) {
                    db.beginTransaction();
                    try {
                        for (String statement : Schema.upgrade(version)) {
                            db.execSQL(statement);
                        }
                        db.setVersion(Db.VERSION);
                        db.setTransactionSuccessful();
                    } finally {
                        db.endTransaction();
                    }
                    requireColumns(db, Db.VERSION);
                }
            } finally {
                db.close();
            }
        } catch (RuntimeException e) {
            throw invalid;
        }
    }

    private static void requireColumns(SQLiteDatabase db, int version) {
        for (String[] table : Schema.tables(version)) {
            // Fails if the table or one of its columns is missing.
            single(db, "SELECT " + table[1] + " FROM " + table[0] + " LIMIT 0");
        }
    }

    private static String single(SQLiteDatabase db, String sql) {
        Cursor c = db.rawQuery(sql, null);
        try {
            return c.moveToFirst() ? c.getString(0) : "";
        } finally {
            c.close();
        }
    }

    /** "wt" truncates an existing file; some providers only accept "w". */
    private static OutputStream openForWrite(Context context, Uri uri) throws IOException {
        OutputStream out;
        try {
            out = context.getContentResolver().openOutputStream(uri, "wt");
        } catch (FileNotFoundException | IllegalArgumentException
                | UnsupportedOperationException e) {
            out = context.getContentResolver().openOutputStream(uri, "w");
        }
        if (out == null) {
            throw new Failure(Failure.Reason.CANNOT_WRITE_CHOSEN);
        }
        return out;
    }

    /** Removes a half-written backup so it is not mistaken for a good one. */
    private static void discard(Context context, Uri uri) {
        try {
            DocumentsContract.deleteDocument(context.getContentResolver(), uri);
        } catch (Exception ignored) {
            // The provider does not support delete; restore would reject the partial file.
        }
    }
}
