package com.tsi.kidsmed.data;

import com.tsi.kidsmed.logic.Failure;
import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import com.tsi.kidsmed.logic.BackupArchive;
import com.tsi.kidsmed.logic.Files;
import com.tsi.kidsmed.logic.ImageMath;

import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.logic.PhotoCrypto;
import com.tsi.kidsmed.logic.PhotoMigration;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PushbackInputStream;
import java.util.UUID;

/** Photos in app-private storage. Decoding methods must run off the main thread. */
public final class PhotoStore {
    private static final int STORED_MAX_SIDE = 2048;

    /** One conversion or read of the whole photo folder at a time. */
    private static final Object MIGRATION_LOCK = new Object();

    private PhotoStore() { }

    /** Folder for half-made encrypted copies; on the same storage so that rename is atomic. */
    private static File tempDirectory(Context context) {
        return new File(context.getFilesDir(), "photo_tmp");
    }

    /** Short-lived plain copies of encrypted PDFs, in app-private cache, deleted after use. */
    public static File plainCache(Context context) {
        File dir = new File(context.getCacheDir(), "plain");
        dir.mkdirs();
        return dir;
    }

    /** Called at app start: plain copies left by a killed process must not stay around. */
    public static void clearPlainCache(Context context) {
        File[] files = plainCache(context).listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
    }

    /**
     * Called at app start. A process that was killed in the middle of an import, a backup or a
     * conversion leaves plain or half-made copies in private folders; none of them is needed.
     */
    public static void clearLeftovers(Context context) {
        File[] cached = context.getCacheDir().listFiles();
        if (cached != null) {
            for (File file : cached) {
                String name = file.getName();
                if (file.isFile() && ((name.startsWith("import") && name.endsWith(".tmp"))
                        || name.equals("export.db") || name.equals("autobackup.tmp"))) {
                    file.delete();
                }
            }
        }
        Files.delete(tempDirectory(context));
        Files.delete(new File(context.getFilesDir(), "restore_photo_tmp"));
    }

    // ---- Encryption at rest. The database is NOT encrypted; only the photos and PDFs are. ----

    /**
     * The bytes of a stored file as the user gave them, decrypting if needed. Whether the file is
     * encrypted is read from the very stream that is returned, so that the one-time conversion,
     * which renames a new file over the old one, cannot make a plain stream out of ciphertext.
     */
    public static InputStream openPlain(Context context, File file) throws IOException {
        PushbackInputStream in = new PushbackInputStream(new FileInputStream(file),
                PhotoCrypto.magicLength());
        boolean handedOver = false;
        try {
            byte[] start = new byte[PhotoCrypto.magicLength()];
            int count = 0;
            while (count < start.length) {
                int read = in.read(start, count, start.length - count);
                if (read == -1) {
                    break;
                }
                count += read;
            }
            if (count > 0) {
                in.unread(start, 0, count);
            }
            if (!PhotoCrypto.isEncrypted(start, count)) {
                handedOver = true;
                return in;
            }
            ByteArrayOutputStream plain = new ByteArrayOutputStream();
            PhotoCrypto.decrypt(in, plain, PhotoKey.get(context));
            return new ByteArrayInputStream(plain.toByteArray());
        } finally {
            if (!handedOver) {
                in.close();
            }
        }
    }

    /** For backups and sharing. */
    public static BackupArchive.Opener opener(final Context context) {
        return new BackupArchive.Opener() {
            @Override
            public InputStream open(File file) throws IOException {
                return openPlain(context, file);
            }
        };
    }

    /** Encrypts a plain stream into the photo folder under the given name, via a temp file. */
    private static void storeEncrypted(Context context, InputStream plain, File target)
            throws IOException {
        byte[] key = PhotoKey.get(context);
        File dir = tempDirectory(context);
        dir.mkdirs();
        File temp = new File(dir, target.getName() + ".new");
        boolean done = false;
        try {
            FileOutputStream out = new FileOutputStream(temp);
            try {
                PhotoCrypto.encrypt(plain, out, key);
                out.flush();
                // On storage before the rename, so that a power cut cannot leave a half file
                // under the photo's name.
                out.getFD().sync();
            } finally {
                out.close();
            }
            done = temp.renameTo(target);
        } finally {
            if (!done) {
                temp.delete();
            }
        }
        if (!done) {
            throw new Failure(Failure.Reason.PHOTO_NOT_SAVED);
        }
    }

    /** True while some stored photo is still a plain file. Cheap when there is none. */
    public static boolean hasPlainPhotos(Context context) {
        return !PhotoMigration.pending(directory(context)).isEmpty();
    }

    /**
     * Converts photos stored by app 5.0 and older. Safe to repeat or resume; see
     * {@link PhotoMigration}. Slow for many photos: call it off the main thread.
     */
    public static int encryptExisting(Context context, PhotoMigration.Progress progress)
            throws IOException {
        synchronized (MIGRATION_LOCK) {
            return PhotoMigration.run(directory(context), tempDirectory(context),
                    PhotoKey.get(context), progress);
        }
    }

    /** Encrypts the photos of a backup that is being restored, before they replace the old ones. */
    static void encryptRestored(Context context, File stagedPhotos, byte[] key)
            throws IOException {
        File temp = new File(context.getFilesDir(), "restore_photo_tmp");
        try {
            PhotoMigration.run(stagedPhotos, temp, key, null);
        } finally {
            Files.delete(temp);
        }
    }

    /** Whether the photo key can be used; the screens say so when photos cannot be shown. */
    public static String keyProblem(Context context) {
        try {
            PhotoKey.get(context);
            return null;
        } catch (IOException e) {
            return Texts.error(Lang.wrap(context), e);
        }
    }

    /** A file the PDF renderer can seek in: the file itself, or a decrypted temporary copy. */
    private static File plainFile(Context context, File file) throws IOException {
        if (!PhotoMigration.isEncrypted(file)) {
            return file;
        }
        File copy = new File(plainCache(context), UUID.randomUUID().toString() + ".pdf");
        boolean done = false;
        try {
            OutputStream out = new FileOutputStream(copy);
            try {
                InputStream in = new FileInputStream(file);
                try {
                    PhotoCrypto.decrypt(in, out, PhotoKey.get(context));
                } finally {
                    in.close();
                }
            } finally {
                out.close();
            }
            done = true;
        } finally {
            if (!done) {
                copy.delete();
            }
        }
        return copy;
    }

    private static void release(File used, File original) {
        if (!used.equals(original)) {
            used.delete();
        }
    }

    public static File directory(Context context) {
        File dir = new File(context.getFilesDir(), "photos");
        dir.mkdirs();
        return dir;
    }

    /** Temporary folder that the camera app writes into. */
    public static File cameraDirectory(Context context) {
        File dir = new File(context.getFilesDir(), "camera_tmp");
        dir.mkdirs();
        return dir;
    }

    /** Returns null for a name that could point outside the photo folder. */
    public static File file(Context context, String name) {
        return BackupArchive.isSafeName(name) ? new File(directory(context), name) : null;
    }

    static void delete(Context context, String name) {
        File file = file(context, name);
        if (file != null) {
            file.delete();
        }
    }

    /** Copies a gallery image into the store and returns the new file name. */
    public static String importUri(Context context, Uri uri) throws IOException {
        requireOtherContent(context, uri);
        File temp = File.createTempFile("import", ".tmp", context.getCacheDir());
        try {
            copyUri(context, uri, temp, BackupArchive.MAX_TOTAL_BYTES);
            return importFile(context, temp);
        } finally {
            temp.delete();
        }
    }

    private static final long MAX_PDF_BYTES = 25L * 1024 * 1024;
    /** PdfRenderer is not thread safe. */
    static final Object PDF_LOCK = new Object();

    public static boolean isPdf(String name) {
        return name.endsWith(".pdf");
    }

    /** Copies a picked PDF into the store after checking that it can be opened. */
    public static String importPdf(Context context, Uri uri) throws IOException {
        requireOtherContent(context, uri);
        File temp = File.createTempFile("import", ".tmp", context.getCacheDir());
        try {
            copyUri(context, uri, temp, MAX_PDF_BYTES);
            if (pdfPageCount(context, temp) < 1) {
                throw new Failure(Failure.Reason.PDF_DAMAGED);
            }
            String name = UUID.randomUUID().toString() + ".pdf";
            File target = new File(directory(context), name);
            InputStream plain = new FileInputStream(temp);
            try {
                storeEncrypted(context, plain, target);
            } finally {
                plain.close();
            }
            return name;
        } finally {
            temp.delete();
        }
    }

    /** Number of pages, or 0 when the file cannot be read. */
    public static int pdfPageCount(Context context, File original) {
        synchronized (PDF_LOCK) {
            File file = null;
            try {
                file = plainFile(context, original);
            } catch (IOException e) {
                return 0;
            }
            try (ParcelFileDescriptor descriptor =
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) {
                PdfRenderer renderer = new PdfRenderer(descriptor);
                try {
                    return renderer.getPageCount();
                } finally {
                    renderer.close();
                }
            } catch (IOException | RuntimeException e) {
                return 0;
            } finally {
                release(file, original);
            }
        }
    }

    /** One page on white, its longer side at most maxSide; null if it cannot be drawn. */
    public static Bitmap renderPdf(Context context, File original, int index, int maxSide) {
        synchronized (PDF_LOCK) {
            File file = null;
            try {
                file = plainFile(context, original);
            } catch (IOException e) {
                return null;
            }
            try (ParcelFileDescriptor descriptor =
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) {
                PdfRenderer renderer = new PdfRenderer(descriptor);
                try {
                    PdfRenderer.Page page = renderer.openPage(index);
                    try {
                        float scale = (float) maxSide
                                / Math.max(1, Math.max(page.getWidth(), page.getHeight()));
                        Bitmap bitmap = Bitmap.createBitmap(
                                Math.max(1, Math.round(page.getWidth() * scale)),
                                Math.max(1, Math.round(page.getHeight() * scale)),
                                Bitmap.Config.ARGB_8888);
                        bitmap.eraseColor(Color.WHITE);
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        return bitmap;
                    } finally {
                        page.close();
                    }
                } finally {
                    renderer.close();
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                return null;
            } finally {
                release(file, original);
            }
        }
    }

    /** Only content URIs from other apps: never let a file path pull in our own private data. */
    private static void requireOtherContent(Context context, Uri uri) throws IOException {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())
                || String.valueOf(uri.getAuthority()).startsWith(context.getPackageName())) {
            throw new Failure(Failure.Reason.UNSUPPORTED_SOURCE);
        }
    }

    private static void copyUri(Context context, Uri uri, File target, long maxBytes)
            throws IOException {
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new Failure(Failure.Reason.CANNOT_OPEN_FILE);
        }
        try {
            OutputStream out = new FileOutputStream(target);
            try {
                byte[] buffer = new byte[64 * 1024];
                long total = 0;
                int read;
                while ((read = in.read(buffer)) != -1) {
                    total += read;
                    if (total > maxBytes) {
                        throw new Failure(Failure.Reason.FILE_TOO_LARGE);
                    }
                    out.write(buffer, 0, read);
                }
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    /** Down-samples, rotates upright and stores as JPEG. */
    public static String importFile(Context context, File source) throws IOException {
        Bitmap bitmap = decode(context, source, STORED_MAX_SIDE);
        if (bitmap == null) {
            throw new Failure(Failure.Reason.NOT_AN_IMAGE);
        }
        bitmap = upright(bitmap, source);
        String name = UUID.randomUUID().toString() + ".jpg";
        File target = new File(directory(context), name);
        // The JPEG is made in memory and written once, encrypted: no plain copy is stored.
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, jpeg)) {
            throw new Failure(Failure.Reason.PHOTO_NOT_SAVED);
        }
        storeEncrypted(context, new ByteArrayInputStream(jpeg.toByteArray()), target);
        return name;
    }

    /** Decodes with down-sampling so the longer side is at most maxSide; null if unreadable. */
    public static Bitmap decode(Context context, File file, int maxSide) {
        if (isPdf(file.getName())) {
            return renderPdf(context, file, 0, maxSide);
        }
        byte[] bytes = readPlain(context, file);
        if (bytes == null) {
            return null;
        }
        return decodeBytes(bytes, maxSide);
    }

    /** Plain bytes of a stored file, or null when it cannot be read (see keyProblem). */
    private static byte[] readPlain(Context context, File file) {
        try {
            InputStream in = openPlain(context, file);
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                Files.copy(in, bytes);
                return bytes.toByteArray();
            } finally {
                in.close();
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** Down-samples an image held in memory. */
    private static Bitmap decodeBytes(byte[] bytes, int maxSide) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }
        options.inSampleSize =
                ImageMath.sampleSize(options.outWidth, options.outHeight, maxSide);
        options.inJustDecodeBounds = false;
        try {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private static Bitmap upright(Bitmap bitmap, File source) throws IOException {
        int orientation = new ExifInterface(source.getPath())
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        Matrix matrix = new Matrix();
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) {
            matrix.postRotate(90);
        } else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) {
            matrix.postRotate(180);
        } else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) {
            matrix.postRotate(270);
        } else {
            return bitmap;
        }
        return Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }
}
