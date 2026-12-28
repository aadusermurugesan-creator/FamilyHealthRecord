package com.tsi.kidsmed.logic;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One-time move of photos stored as plain files (app 5.0 and older) to encrypted files.
 *
 * <p>For each plain file: encrypt into a temporary file in a separate folder on the same storage,
 * decrypt that temporary file again and compare it with the original, and only then replace the
 * original by renaming (atomic on the same file system). A plain file is never deleted or
 * changed unless its encrypted copy has been read back and matched. An interrupted run leaves
 * plain files plus, at most, a stray temporary file, which the next run removes; running again
 * simply continues with the files that are still plain.
 */
public final class PhotoMigration {
    /** Turns plain bytes into the encrypted form; replaceable so that tests can break it. */
    public interface Sealer {
        void seal(InputStream plain, OutputStream target) throws IOException;
    }

    /** Told after each file; also lets the screen show "3 of 10". */
    public interface Progress {
        void done(int finished, int total);
    }

    private PhotoMigration() { }

    /** Whether the file starts with the encrypted-photo marker. */
    public static boolean isEncrypted(File file) {
        byte[] start = new byte[PhotoCrypto.magicLength()];
        try {
            InputStream in = new FileInputStream(file);
            try {
                int count = 0;
                while (count < start.length) {
                    int read = in.read(start, count, start.length - count);
                    if (read == -1) {
                        break;
                    }
                    count += read;
                }
                return PhotoCrypto.isEncrypted(start, count);
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return false;
        }
    }

    /** The photo files that are still plain. */
    public static List<File> pending(File photoDir) {
        List<File> result = new ArrayList<File>();
        File[] files = photoDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && BackupArchive.isSafeName(file.getName())
                        && !isEncrypted(file)) {
                    result.add(file);
                }
            }
        }
        return result;
    }

    /** Runs with the real encryption. */
    public static int run(File photoDir, File tempDir, final byte[] key, Progress progress)
            throws IOException {
        return run(photoDir, tempDir, key, new Sealer() {
            @Override
            public void seal(InputStream plain, OutputStream target) throws IOException {
                PhotoCrypto.encrypt(plain, target, key);
            }
        }, progress);
    }

    /** Returns how many files were converted. Stops at the first file that cannot be verified. */
    public static int run(File photoDir, File tempDir, byte[] key, Sealer sealer,
            Progress progress) throws IOException {
        if (!tempDir.isDirectory() && !tempDir.mkdirs()) {
            throw new Failure(Failure.Reason.PHOTO_NOT_SAVED);
        }
        File[] stale = tempDir.listFiles();
        if (stale != null) {
            for (File file : stale) {
                // Only ever a half-made copy: the original is still in the photo folder.
                file.delete();
            }
        }
        List<File> work = pending(photoDir);
        int finished = 0;
        for (File plain : work) {
            File sealed = new File(tempDir, plain.getName() + ".tmp");
            try {
                InputStream in = new FileInputStream(plain);
                try {
                    FileOutputStream out = new FileOutputStream(sealed);
                    try {
                        sealer.seal(in, out);
                        out.flush();
                        // On storage before the rename: after a power cut the new name must
                        // never point at a file that is empty or half written.
                        out.getFD().sync();
                    } finally {
                        out.close();
                    }
                } finally {
                    in.close();
                }
                if (!matches(plain, sealed, key)) {
                    throw new Failure(Failure.Reason.PHOTO_NOT_VERIFIED);
                }
                if (!sealed.renameTo(plain)) {
                    throw new Failure(Failure.Reason.PHOTO_NOT_SAVED);
                }
            } finally {
                sealed.delete();
            }
            finished++;
            if (progress != null) {
                progress.done(finished, work.size());
            }
        }
        return finished;
    }

    /**
     * True when decrypting the sealed file gives exactly the plain file. Both are read in small
     * pieces, so a large file cannot run the app out of memory.
     */
    private static boolean matches(File plain, File sealed, byte[] key) throws IOException {
        final MessageDigest sha = newDigest();
        InputStream in = new FileInputStream(sealed);
        try {
            PhotoCrypto.decrypt(in, new OutputStream() {
                @Override
                public void write(int b) {
                    sha.update((byte) b);
                }

                @Override
                public void write(byte[] b, int off, int len) {
                    sha.update(b, off, len);
                }
            }, key);
        } catch (Failure e) {
            return false;
        } finally {
            in.close();
        }
        return Arrays.equals(sha.digest(), digest(new FileInputStream(plain)));
    }

    private static MessageDigest newDigest() throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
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
        } finally {
            in.close();
        }
    }
}
