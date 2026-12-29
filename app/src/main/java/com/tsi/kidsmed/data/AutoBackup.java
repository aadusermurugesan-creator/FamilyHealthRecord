package com.tsi.kidsmed.data;

import com.tsi.kidsmed.logic.Failure;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.util.Log;

import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.R;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.logic.BackupArchive;
import com.tsi.kidsmed.logic.BackupCrypto;
import com.tsi.kidsmed.logic.BackupDecision;
import com.tsi.kidsmed.logic.BackupVersions;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.SafeCopy;
import com.tsi.kidsmed.logic.Secrets;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Keeps one password-protected backup file, chosen in the system file picker (for example in
 * Google Drive), up to date. The app has no network access: a cloud storage app uploads the file
 * itself. These settings are not part of backups and are lost on uninstall; the password alone
 * opens the file afterwards.
 */
public final class AutoBackup {
    private static final String PREFS = "autobackup";
    private static final int JOB_ID = 41;
    private static final int MAX_RETRIES = 5;
    /** Marks a stored error that is translated when shown. */
    private static final String CODE = "code:";

    /** Result of one attempt, in words for the user. */
    public static final class Outcome {
        public final boolean saved;
        public final boolean retry;
        public final String message;

        private Outcome(boolean saved, boolean retry, String message) {
            this.saved = saved;
            this.retry = retry;
            this.message = message;
        }
    }

    private AutoBackup() { }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isSetUp(Context context) {
        return prefs(context).contains("uri");
    }

    /**
     * False when a backup folder is set up but the system no longer lets the app write to it
     * (the user revoked the access, or the folder was removed). Other modes return true here.
     */
    public static boolean hasAccess(Context context) {
        if (!isSetUp(context) || !isFolder(context)) {
            return true;
        }
        String stored = prefs(context).getString("uri", "");
        try {
            for (android.content.UriPermission p
                    : context.getContentResolver().getPersistedUriPermissions()) {
                if (p.isWritePermission() && p.getUri().toString().equals(stored)) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            return true;
        }
        return false;
    }

    public static boolean isPaused(Context context) {
        return prefs(context).getBoolean("paused", false);
    }

    /** Set around a restore, so that the backup file is not replaced behind the user's back. */
    public static void setPaused(Context context, boolean paused) {
        prefs(context).edit().putBoolean("paused", paused).commit();
    }

    /** Called for every change to the data. */
    public static synchronized void changed(Context context) {
        SharedPreferences prefs = prefs(context);
        prefs.edit().putLong("changes", prefs.getLong("changes", 0) + 1).apply();
    }

    public static boolean hasUnsavedChanges(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs.getLong("changes", 0) != prefs.getLong("saved_changes", -1);
    }

    /** When the file was last written and verified, in milliseconds; 0 when never. */
    public static long savedAt(Context context) {
        return prefs(context).getLong("saved_at", 0);
    }

    /** When the file was last written and checked, or "". */
    public static String lastSaved(Context context) {
        long at = prefs(context).getLong("saved_at", 0);
        return at == 0 ? "" : Dates.display(Dates.today(at, java.util.TimeZone.getDefault()))
                + ", " + DateFormat.getTimeInstance(DateFormat.SHORT, Locale.ENGLISH)
                        .format(new Date(at));
    }

    /** The last failure in the chosen language, or "" after a success. */
    public static String error(Context context) {
        String stored = prefs(context).getString("error", "");
        if (stored.startsWith(CODE)) {
            return Texts.reason(Lang.wrap(context),
                    Failure.Reason.valueOf(stored.substring(CODE.length())));
        }
        return stored;
    }

    public static String fileName(Context context) {
        return prefs(context).getString("name", "");
    }

    /** True for a file in Google Drive, where the upload happens later. */
    public static boolean inDrive(Context context) {
        return prefs(context).getString("uri", "")
                .startsWith("content://com.google.android.apps.docs");
    }

    /** True when backups go into a folder (versions); false for the single file of app 5.0. */
    public static boolean isFolder(Context context) {
        return "folder".equals(prefs(context).getString("mode", "file"));
    }

    /** One saved backup file in the folder. */
    public static final class Version {
        public final String id;
        public final String name;
        public final long size;
        private final Uri tree;

        Version(Uri tree, String id, String name, long size) {
            this.tree = tree;
            this.id = id;
            this.name = name;
            this.size = size;
        }

        /** Address of the file, usable with the permission kept for the folder. */
        public Uri uri() {
            return DocumentsContract.buildDocumentUriUsingTree(tree, id);
        }

        /** When it was made, from its name: "2026-12-17 14:09". */
        public String stamp() {
            return BackupVersions.stamp(name);
        }
    }

    /** The versions as last seen (stored after every backup; no provider call is made here). */
    public static List<Version> versions(Context context) {
        List<Version> result = new ArrayList<Version>();
        SharedPreferences prefs = prefs(context);
        if (!isFolder(context)) {
            return result;
        }
        Uri tree = Uri.parse(prefs.getString("uri", ""));
        for (String line : prefs.getString("versions", "").split("\n")) {
            String[] parts = line.split("\t");
            if (parts.length == 3 && BackupVersions.isOurs(parts[1])) {
                try {
                    result.add(new Version(tree, parts[0], parts[1], Long.parseLong(parts[2])));
                } catch (NumberFormatException ignored) {
                    // A damaged line is skipped; the next backup rewrites the list.
                }
            }
        }
        return result;
    }

    /**
     * Starts using a folder chosen with the system folder picker. Only new files are created in
     * it: nothing already there is ever overwritten, and only files with this app's own backup
     * names are ever deleted (the oldest, after the newest three exist). The password is turned
     * into a key at once; only that key is kept, encrypted by the Android Keystore.
     */
    public static void setUpFolder(Context context, Uri tree, char[] password)
            throws IOException {
        int access = Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        Uri folder;
        try {
            context.getContentResolver().takePersistableUriPermission(tree, access);
            folder = DocumentsContract.buildDocumentUriUsingTree(tree,
                    DocumentsContract.getTreeDocumentId(tree));
        } catch (SecurityException | IllegalArgumentException e) {
            throw new Failure(Failure.Reason.LOCATION_NOT_ALLOWED, e);
        }
        long flags;
        try {
            flags = Long.parseLong(column(context, folder, DocumentsContract.Document.COLUMN_FLAGS));
        } catch (NumberFormatException e) {
            flags = 0;
        }
        if ((flags & DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) == 0) {
            release(context, tree);
            throw new Failure(Failure.Reason.FOLDER_UNUSABLE);
        }
        BackupCrypto.Key key = BackupCrypto.deriveKey(password);
        synchronized (BackupService.OPERATION) {
            String previous = prefs(context).getString("uri", "");
            String sealed = KeyVault.seal(key.bytes);
            long changes = prefs(context).getLong("changes", 0);
            prefs(context).edit().clear()
                    .putString("uri", tree.toString())
                    .putString("mode", "folder")
                    .putString("name", column(context, folder,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME))
                    .putString("salt", Secrets.hex(key.salt))
                    .putInt("iterations", key.iterations)
                    .putString("key", sealed)
                    .putLong("changes", changes)
                    .commit();
            if (!previous.isEmpty() && !previous.equals(tree.toString())) {
                release(context, Uri.parse(previous));
            }
        }
    }

    public static void turnOff(Context context) {
        synchronized (BackupService.OPERATION) {
            String uri = prefs(context).getString("uri", "");
            if (!uri.isEmpty()) {
                release(context, Uri.parse(uri));
            }
            prefs(context).edit().clear().commit();
            KeyVault.forget();
            scheduler(context).cancel(JOB_ID);
        }
    }

    /** Runs the backup shortly, outside the screens. The job survives the app being closed. */
    public static void scheduleIfNeeded(Context context) {
        if (!isSetUp(context) || isPaused(context) || !hasUnsavedChanges(context)) {
            return;
        }
        scheduler(context).schedule(new JobInfo.Builder(JOB_ID,
                new ComponentName(context, BackupJob.class))
                .setOverrideDeadline(0)
                .setPersisted(true)
                .build());
    }

    private static JobScheduler scheduler(Context context) {
        return (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    }

    /** Builds the whole backup on the phone, then copies it over the chosen file. Slow. */
    public static Outcome run(final Context context, boolean asked) {
        synchronized (BackupService.OPERATION) {
            SharedPreferences prefs = prefs(context);
            Context words = Lang.wrap(context);
            File database = null;
            File local = new File(context.getCacheDir(), "autobackup.tmp");
            try {
                long changes;
                BackupDecision decision;
                synchronized (Db.LOCK) {
                    changes = prefs.getLong("changes", 0);
                    decision = BackupDecision.of(isSetUp(context), isPaused(context),
                            new Repo(context).children().size(), changes,
                            prefs.getLong("saved_changes", -1), asked);
                    if (decision == BackupDecision.WRITE) {
                        database = BackupService.copyDatabase(context);
                    }
                }
                if (decision != BackupDecision.WRITE) {
                    return new Outcome(false, false, words.getString(
                            decision == BackupDecision.NOTHING_TO_SAVE
                                    ? R.string.nothing_to_back_up : R.string.no_backup_needed));
                }
                BackupCrypto.Key key = new BackupCrypto.Key(
                        Secrets.unhex(prefs.getString("salt", "")),
                        prefs.getInt("iterations", 0),
                        KeyVault.open(prefs.getString("key", "")));
                OutputStream out = new FileOutputStream(local);
                try {
                    BackupCrypto.Encryptor sealed = BackupCrypto.encrypt(out, key);
                    BackupArchive.write(database, PhotoStore.directory(context), sealed,
                            PhotoStore.opener(context));
                    sealed.finish();
                } finally {
                    out.close();
                }
                // A change made while the file was built may have removed photos from it. The
                // earlier backup is kept and the job runs again.
                if (prefs.getLong("changes", 0) != changes) {
                    return new Outcome(false, true,
                            Texts.reason(words, Failure.Reason.CHANGED_DURING_BACKUP));
                }
                // Recorded before writing: a failure or a killed process leaves the file
                // incomplete, so it must be written again even if nothing else changes.
                if (isFolder(context)) {
                    // A new file is made next to the earlier ones, which stay as they are.
                    writeVersion(context, local, key);
                } else {
                    prefs.edit().remove("saved_changes")
                            .putString("error", CODE + Failure.Reason.BACKUP_INTERRUPTED.name())
                            .commit();
                    copyToChosenFile(context, local, Uri.parse(prefs.getString("uri", "")));
                }
                SharedPreferences.Editor done = prefs.edit().putLong("saved_changes", changes)
                        .putLong("saved_at", System.currentTimeMillis())
                        .remove("error").remove("retries");
                // Only a request by the user ends the pause: a restore may have been started
                // while this backup was running.
                if (asked) {
                    done.putBoolean("paused", false);
                }
                done.commit();
                context.getSharedPreferences("app", Context.MODE_PRIVATE).edit()
                        .putString("last_backup", Dates.today()).commit();
                return new Outcome(true, false, words.getString(
                        inDrive(context) ? R.string.saved_drive : R.string.saved_file));
            } catch (SecurityException e) {
                return failed(context, new Failure(Failure.Reason.ACCESS_WITHDRAWN, e), false);
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                int retries = prefs.getInt("retries", 0) + 1;
                prefs.edit().putInt("retries", retries).commit();
                return failed(context, e.getMessage() == null
                        ? new Failure(Failure.Reason.WRITE_FAILED, e) : e, retries < MAX_RETRIES);
            } finally {
                if (database != null) {
                    database.delete();
                }
                local.delete();
            }
        }
    }

    private static Outcome failed(Context context, Throwable e, boolean retry) {
        Log.e("AutoBackup", "Backup failed", e);
        String stored = e instanceof Failure
                ? CODE + ((Failure) e).reason.name() : String.valueOf(e.getMessage());
        prefs(context).edit().putString("error", stored).commit();
        Context words = Lang.wrap(context);
        return new Outcome(false, retry,
                words.getString(R.string.backup_failed_reason, Texts.error(words, e)));
    }

    /**
     * Writes the finished backup as a new file in the folder, proves that it can be opened, and
     * only then removes versions beyond the newest {@link BackupVersions#KEEP}. A new file that
     * fails is deleted again; earlier versions are not touched in that case.
     */
    private static void writeVersion(Context context, File local, BackupCrypto.Key key)
            throws IOException {
        Uri tree = Uri.parse(prefs(context).getString("uri", ""));
        String rootId = DocumentsContract.getTreeDocumentId(tree);
        Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
        Calendar now = Calendar.getInstance();
        Uri created = DocumentsContract.createDocument(context.getContentResolver(), folder,
                "application/octet-stream", BackupVersions.name(now.get(Calendar.YEAR),
                        now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
                        now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
                        now.get(Calendar.SECOND)));
        if (created == null) {
            throw new Failure(Failure.Reason.FOLDER_UNUSABLE);
        }
        boolean good = false;
        try {
            // Written and read back byte for byte, then opened with the key: the whole archive
            // is decrypted and its manifest checked.
            copyToChosenFile(context, local, created);
            InputStream in = new java.io.FileInputStream(local);
            try {
                BackupArchive.verify(BackupCrypto.decrypt(in, key));
            } catch (IOException e) {
                throw new Failure(Failure.Reason.BACKUP_NOT_VERIFIED, e);
            } finally {
                in.close();
            }
            good = true;
        } finally {
            if (!good) {
                try {
                    DocumentsContract.deleteDocument(context.getContentResolver(), created);
                } catch (Exception ignored) {
                    // Only the new, unfinished file; the earlier versions were not touched.
                }
            }
        }
        rotate(context, tree, rootId, column(context, created,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME));
    }

    /** Deletes our own oldest versions and remembers what is left. Never fails the backup. */
    private static void rotate(Context context, Uri tree, String rootId, String newest) {
        try {
            List<String[]> found = listFolder(context, tree, rootId);
            List<String> names = new ArrayList<String>();
            for (String[] entry : found) {
                names.add(entry[1]);
            }
            // Only when the folder listing shows the new file: if it does not, the listing is
            // not to be trusted and nothing is deleted.
            List<String> doomed = names.contains(newest) && !newest.isEmpty()
                    ? BackupVersions.toDelete(names, newest) : new ArrayList<String>();
            List<String> deleted = new ArrayList<String>();
            for (String old : doomed) {
                if (java.util.Collections.frequency(names, old) != 1) {
                    // Two files with one name (Drive allows it): never guess which is which.
                    continue;
                }
                for (String[] entry : found) {
                    if (entry[1].equals(old)) {
                        if (DocumentsContract.deleteDocument(context.getContentResolver(),
                                DocumentsContract.buildDocumentUriUsingTree(tree, entry[0]))) {
                            deleted.add(old);
                        }
                    }
                }
            }
            StringBuilder kept = new StringBuilder();
            for (String name : BackupVersions.newestFirst(names)) {
                if (deleted.contains(name)) {
                    continue;
                }
                for (String[] entry : found) {
                    if (entry[1].equals(name)) {
                        kept.append(entry[0]).append('\t').append(name).append('\t')
                                .append(entry[2]).append('\n');
                    }
                }
            }
            prefs(context).edit().putString("versions", kept.toString()).commit();
        } catch (Exception e) {
            // Includes the checked FileNotFoundException that deleteDocument declares in newer
            // SDKs: tidying old versions must never fail a backup that is already verified.
            Log.e("AutoBackup", "Could not tidy old versions", e);
        }
    }

    /** Children of the folder as {document id, name, size}. */
    private static List<String[]> listFolder(Context context, Uri tree, String rootId) {
        List<String[]> result = new ArrayList<String[]>();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId);
        Cursor c = context.getContentResolver().query(children, new String[] {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE}, null, null, null);
        if (c == null) {
            return result;
        }
        try {
            while (c.moveToNext()) {
                String name = c.getString(1);
                if (name != null) {
                    result.add(new String[] {c.getString(0), name,
                            String.valueOf(c.isNull(2) ? 0 : c.getLong(2))});
                }
            }
        } finally {
            c.close();
        }
        return result;
    }

    private static void copyToChosenFile(final Context context, File local, final Uri uri)
            throws IOException {
        SafeCopy.write(local, new SafeCopy.Target() {
            @Override
            public OutputStream openWrite(String mode) throws IOException {
                return context.getContentResolver().openOutputStream(uri, mode);
            }

            @Override
            public InputStream openRead() throws IOException {
                return context.getContentResolver().openInputStream(uri);
            }
        });
    }

    private static String column(Context context, Uri uri, String name) {
        try {
            Cursor c = context.getContentResolver()
                    .query(uri, new String[] {name}, null, null, null);
            if (c == null) {
                return "";
            }
            try {
                String value = c.moveToFirst() ? c.getString(0) : null;
                return value == null ? "" : value;
            } finally {
                c.close();
            }
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static void release(Context context, Uri uri) {
        try {
            context.getContentResolver().releasePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Already withdrawn.
        }
    }
}
