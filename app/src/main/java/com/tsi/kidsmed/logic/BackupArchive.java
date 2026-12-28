package com.tsi.kidsmed.logic;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backup zip format: data.db, photos/&lt;name&gt;, and a final manifest. The manifest is written
 * last so that a truncated file is detected. Extraction accepts only these exact entry names,
 * which blocks zip path traversal.
 */
public final class BackupArchive {
    public static final String DB_ENTRY = "data.db";
    public static final String PHOTO_PREFIX = "photos/";
    private static final String MANIFEST = "manifest.txt";
    private static final String HEADER = "KidsMedicalRecord\nformat=1\nphotos=";
    private static final int MAX_ENTRIES = 20000;
    public static final long MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024;

    private BackupArchive() { }

    /** A plain file name: no separators, no leading dot. */
    public static boolean isSafeName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,99}");
    }

    /** Gives the plain bytes of a stored photo (decrypting it if it is encrypted). */
    public interface Opener {
        InputStream open(File file) throws IOException;
    }

    private static final Opener RAW = new Opener() {
        @Override
        public InputStream open(File file) throws IOException {
            return new FileInputStream(file);
        }
    };

    public static void write(File database, File photoDir, OutputStream out) throws IOException {
        write(database, photoDir, out, RAW);
    }

    /**
     * Backups always hold plain photos: they are protected by the backup password, and a new
     * phone has another Keystore key. The opener decrypts what the phone stored.
     */
    public static void write(File database, File photoDir, OutputStream out, Opener opener)
            throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        add(zip, DB_ENTRY, database);
        int photos = 0;
        File[] files = photoDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && isSafeName(file.getName())) {
                    zip.putNextEntry(new ZipEntry(PHOTO_PREFIX + file.getName()));
                    InputStream in = opener.open(file);
                    try {
                        Files.copy(in, zip);
                    } finally {
                        in.close();
                    }
                    zip.closeEntry();
                    photos++;
                }
            }
        }
        zip.putNextEntry(new ZipEntry(MANIFEST));
        zip.write((HEADER + photos).getBytes("UTF-8"));
        zip.closeEntry();
        // finish() writes the directory; the caller owns and closes the stream.
        zip.finish();
        zip.flush();
    }

    /** Extracts into an empty staging folder. Throws if the archive is not a complete backup. */
    public static void extract(InputStream in, File database, File photoDir, long maxBytes)
            throws IOException {
        if (!photoDir.isDirectory() && !photoDir.mkdirs()) {
            throw new Failure(Failure.Reason.RESTORE_FOLDER);
        }
        ZipInputStream zip = new ZipInputStream(in);
        Set<String> seen = new HashSet<String>();
        String manifest = null;
        int photos = 0;
        long total = 0;
        byte[] buffer = new byte[64 * 1024];
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            String name = entry.getName();
            if (manifest != null || !seen.add(name) || seen.size() > MAX_ENTRIES) {
                throw invalid();
            }
            OutputStream out;
            java.io.ByteArrayOutputStream text = null;
            if (DB_ENTRY.equals(name)) {
                out = new FileOutputStream(database);
            } else if (MANIFEST.equals(name)) {
                out = text = new java.io.ByteArrayOutputStream();
            } else if (name.startsWith(PHOTO_PREFIX)
                    && isSafeName(name.substring(PHOTO_PREFIX.length()))) {
                out = new FileOutputStream(
                        new File(photoDir, name.substring(PHOTO_PREFIX.length())));
                photos++;
            } else {
                throw invalid();
            }
            try {
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    total += read;
                    if (total > maxBytes || (text != null && text.size() > 1024)) {
                        throw new Failure(Failure.Reason.BACKUP_TOO_LARGE);
                    }
                    out.write(buffer, 0, read);
                }
            } finally {
                out.close();
            }
            if (text != null) {
                manifest = text.toString("UTF-8");
            }
        }
        // The zip reader stops before the end of the stream. Read on, so that a protected
        // backup is checked up to its last chunk.
        while (in.read(buffer) != -1) {
            // Only the check is needed.
        }
        if (manifest == null || !seen.contains(DB_ENTRY) || !manifest.equals(HEADER + photos)) {
            throw invalid();
        }
    }

    /**
     * Reads a whole (already decrypted) backup and checks that it is complete, without keeping
     * anything. Used to prove that a freshly written backup file can be opened.
     */
    public static void verify(InputStream in) throws IOException {
        ZipInputStream zip = new ZipInputStream(in);
        Set<String> seen = new HashSet<String>();
        String manifest = null;
        int photos = 0;
        byte[] buffer = new byte[64 * 1024];
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            String name = entry.getName();
            if (manifest != null || !seen.add(name) || seen.size() > MAX_ENTRIES) {
                throw invalid();
            }
            java.io.ByteArrayOutputStream text = MANIFEST.equals(name)
                    ? new java.io.ByteArrayOutputStream() : null;
            if (text == null && !DB_ENTRY.equals(name)
                    && !(name.startsWith(PHOTO_PREFIX)
                            && isSafeName(name.substring(PHOTO_PREFIX.length())))) {
                throw invalid();
            }
            if (name.startsWith(PHOTO_PREFIX)) {
                photos++;
            }
            int read;
            while ((read = zip.read(buffer)) != -1) {
                if (text != null && text.size() < 1024) {
                    text.write(buffer, 0, read);
                }
            }
            if (text != null) {
                manifest = text.toString("UTF-8");
            }
        }
        while (in.read(buffer) != -1) {
            // Reads on to the last chunk, so that every tag is checked.
        }
        if (manifest == null || !seen.contains(DB_ENTRY) || !manifest.equals(HEADER + photos)) {
            throw invalid();
        }
    }

    private static IOException invalid() {
        return new Failure(Failure.Reason.NOT_A_BACKUP);
    }

    private static void add(ZipOutputStream zip, String name, File file) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        InputStream in = new FileInputStream(file);
        try {
            Files.copy(in, zip);
        } finally {
            in.close();
        }
        zip.closeEntry();
    }
}
