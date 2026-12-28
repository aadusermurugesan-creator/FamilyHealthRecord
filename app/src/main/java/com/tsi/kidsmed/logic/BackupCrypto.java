package com.tsi.kidsmed.logic;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PushbackInputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password protection for backups: AES-256-GCM with a PBKDF2 key, in chunks so that memory use
 * does not grow with the backup size.
 *
 * <pre>
 * header: "FHRENC01", iterations (int), salt (16), nonce prefix (8)
 * chunk:  last flag (byte), length (int), ciphertext with tag
 * </pre>
 * Each nonce holds the chunk number, and the header and last flag are authenticated, so changed,
 * reordered, missing or extra data is detected.
 */
public final class BackupCrypto {
    private static final byte[] MAGIC = {'F', 'H', 'R', 'E', 'N', 'C', '0', '1'};
    private static final int HEADER = 8 + 4 + Secrets.SALT_BYTES + 8;
    private static final int CHUNK = 64 * 1024;
    private static final int TAG = 16;
    public static final int ITERATIONS = 200000;
    private static final int MAX_ITERATIONS = 2000000;
    public static final int MIN_PASSWORD = 8;

    private BackupCrypto() { }

    /** True when the stream starts like a protected backup. Nothing is consumed. */
    public static boolean isEncrypted(PushbackInputStream in) throws IOException {
        byte[] start = new byte[MAGIC.length];
        int count = 0;
        while (count < start.length) {
            int read = in.read(start, count, start.length - count);
            if (read == -1) {
                break;
            }
            count += read;
        }
        in.unread(start, 0, count);
        return count == start.length && Arrays.equals(start, MAGIC);
    }

    /** A key derived from a password, with what is needed to derive it again. */
    public static final class Key {
        public final byte[] salt;
        public final int iterations;
        public final byte[] bytes;

        public Key(byte[] salt, int iterations, byte[] bytes) {
            this.salt = salt;
            this.iterations = iterations;
            this.bytes = bytes;
        }
    }

    /** Slow. Automatic backups keep the result, so that the password itself is not stored. */
    public static Key deriveKey(char[] password) {
        byte[] salt = Secrets.random(Secrets.SALT_BYTES);
        return new Key(salt, ITERATIONS, Secrets.pbkdf2(password, salt, ITERATIONS, 32));
    }

    /** Call finish() on the result to write the last chunk; the target is not closed. */
    public static Encryptor encrypt(OutputStream target, char[] password) throws IOException {
        return new Encryptor(target, deriveKey(password));
    }

    /** As above with a kept key; the file still opens with the password it came from. */
    public static Encryptor encrypt(OutputStream target, Key key) throws IOException {
        return new Encryptor(target, key);
    }

    public static InputStream decrypt(InputStream source, char[] password) throws IOException {
        return new Decryptor(source, password, null);
    }

    /** Opens a backup with the kept key (automatic backups), without the password. */
    public static InputStream decrypt(InputStream source, Key key) throws IOException {
        return new Decryptor(source, null, new SecretKeySpec(key.bytes, "AES"));
    }

    private static SecretKeySpec key(char[] password, byte[] header) {
        byte[] salt = Arrays.copyOfRange(header, 12, 12 + Secrets.SALT_BYTES);
        int iterations = ByteBuffer.wrap(header, 8, 4).getInt();
        return new SecretKeySpec(Secrets.pbkdf2(password, salt, iterations, 32), "AES");
    }

    private static byte[] apply(int mode, SecretKeySpec key, byte[] header, int number,
            boolean last, byte[] data, int length) throws GeneralSecurityException {
        byte[] nonce = ByteBuffer.allocate(12)
                .put(header, HEADER - 8, 8).putInt(number).array();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG * 8, nonce));
        cipher.updateAAD(header);
        cipher.updateAAD(new byte[] {(byte) (last ? 1 : 0)});
        return cipher.doFinal(data, 0, length);
    }

    public static final class Encryptor extends OutputStream {
        private final DataOutputStream out;
        private final byte[] header;
        private final SecretKeySpec key;
        private final byte[] buffer = new byte[CHUNK];
        private int used;
        private int number;
        private boolean finished;

        private Encryptor(OutputStream target, Key derived) throws IOException {
            out = new DataOutputStream(target);
            // A new random nonce prefix for every file, also when the key is reused.
            header = ByteBuffer.allocate(HEADER).put(MAGIC).putInt(derived.iterations)
                    .put(derived.salt).put(Secrets.random(8)).array();
            key = new SecretKeySpec(derived.bytes, "AES");
            out.write(header);
        }

        @Override
        public void write(int b) throws IOException {
            write(new byte[] {(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] data, int offset, int length) throws IOException {
            if (finished) {
                throw new Failure(Failure.Reason.BACKUP_COMPLETE_ALREADY);
            }
            while (length > 0) {
                // A full buffer is written only when more data follows: it is not the last one.
                if (used == CHUNK) {
                    chunk(false);
                }
                int copy = Math.min(length, CHUNK - used);
                System.arraycopy(data, offset, buffer, used, copy);
                used += copy;
                offset += copy;
                length -= copy;
            }
        }

        public void finish() throws IOException {
            if (!finished) {
                chunk(true);
                out.flush();
                finished = true;
            }
        }

        private void chunk(boolean last) throws IOException {
            try {
                byte[] sealed = apply(Cipher.ENCRYPT_MODE, key, header, number++, last,
                        buffer, used);
                out.writeByte(last ? 1 : 0);
                out.writeInt(sealed.length);
                out.write(sealed);
                used = 0;
            } catch (GeneralSecurityException e) {
                throw new Failure(Failure.Reason.PROTECT_FAILED, e);
            }
        }
    }

    private static final class Decryptor extends InputStream {
        private final DataInputStream in;
        private final byte[] header = new byte[HEADER];
        private final SecretKeySpec key;
        private byte[] plain = new byte[0];
        private int position;
        private int number;
        private boolean last;

        Decryptor(InputStream source, char[] password, SecretKeySpec kept) throws IOException {
            in = new DataInputStream(source);
            try {
                in.readFully(header);
            } catch (EOFException e) {
                throw damaged();
            }
            int iterations = ByteBuffer.wrap(header, 8, 4).getInt();
            if (!Arrays.equals(Arrays.copyOf(header, MAGIC.length), MAGIC)
                    || iterations < 1 || iterations > MAX_ITERATIONS) {
                throw damaged();
            }
            key = kept != null ? kept : key(password, header);
            // Reading the first chunk now reports a wrong password before anything is written.
            next();
        }

        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            return read(one, 0, 1) == -1 ? -1 : one[0] & 0xff;
        }

        @Override
        public int read(byte[] target, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            while (position == plain.length) {
                if (last) {
                    return -1;
                }
                next();
            }
            int copy = Math.min(length, plain.length - position);
            System.arraycopy(plain, position, target, offset, copy);
            position += copy;
            return copy;
        }

        private void next() throws IOException {
            try {
                int flag = in.readUnsignedByte();
                int length = in.readInt();
                if (flag > 1 || length < TAG || length > CHUNK + TAG) {
                    throw damaged();
                }
                byte[] sealed = new byte[length];
                in.readFully(sealed);
                last = flag == 1;
                plain = apply(Cipher.DECRYPT_MODE, key, header, number++, last, sealed, length);
                position = 0;
                if (last && in.read() != -1) {
                    throw damaged();
                }
            } catch (EOFException e) {
                throw new Failure(Failure.Reason.BACKUP_INCOMPLETE);
            } catch (GeneralSecurityException e) {
                if (number == 1) {
                    throw new Failure(Failure.Reason.WRONG_PASSWORD);
                }
                throw damaged();
            }
        }

        private static IOException damaged() {
            return new Failure(Failure.Reason.BACKUP_DAMAGED);
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}
