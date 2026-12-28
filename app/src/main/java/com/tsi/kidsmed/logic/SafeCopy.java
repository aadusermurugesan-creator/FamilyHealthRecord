package com.tsi.kidsmed.logic;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Replaces the content of a document with a finished local file, and reads it back. Success is
 * reported only when the document holds exactly the same bytes.
 */
public final class SafeCopy {
    /** Truncating modes first; "w" alone may leave old bytes, which the read-back catches. */
    private static final String[] MODES = {"rwt", "wt", "w"};

    /** The document to write. */
    public interface Target {
        OutputStream openWrite(String mode) throws IOException;
        InputStream openRead() throws IOException;
    }

    private SafeCopy() { }

    public static void write(File source, Target target) throws IOException {
        if (source.length() == 0) {
            // Never empty the existing backup.
            throw new Failure(Failure.Reason.NOTHING_TO_WRITE);
        }
        OutputStream out = open(target);
        try {
            InputStream in = new FileInputStream(source);
            try {
                Files.copy(in, out);
            } finally {
                in.close();
            }
            out.flush();
        } finally {
            out.close();
        }
        InputStream written = target.openRead();
        if (written == null) {
            throw incomplete();
        }
        InputStream original = new FileInputStream(source);
        try {
            if (!Arrays.equals(digest(original), digest(written))) {
                throw incomplete();
            }
        } finally {
            original.close();
            written.close();
        }
    }

    private static OutputStream open(Target target) throws IOException {
        for (String mode : MODES) {
            try {
                OutputStream out = target.openWrite(mode);
                if (out != null) {
                    return out;
                }
            } catch (FileNotFoundException | IllegalArgumentException
                    | UnsupportedOperationException e) {
                // This provider does not offer the mode; try the next one.
            }
        }
        throw new Failure(Failure.Reason.CANNOT_OPEN_WRITING);
    }

    private static IOException incomplete() {
        return new Failure(Failure.Reason.NOT_SAVED_COMPLETELY);
    }

    private static byte[] digest(InputStream in) throws IOException {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                sha.update(buffer, 0, read);
            }
            return sha.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
