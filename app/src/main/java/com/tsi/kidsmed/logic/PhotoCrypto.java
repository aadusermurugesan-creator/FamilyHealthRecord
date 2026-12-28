package com.tsi.kidsmed.logic;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts one stored photo or PDF with AES-256-GCM, in chunks of 64 KiB so that large files do
 * not need to fit in memory. File layout: 8 bytes magic, 8 random bytes (the start of every
 * nonce), then chunks of [flag byte: 1 = last][length][ciphertext with tag]. The chunk number is
 * part of the nonce and the flag is authenticated, so reordering, cutting off or extending a file
 * is detected. The key (32 bytes) comes from the caller; here it never touches Android.
 */
public final class PhotoCrypto {
    private static final byte[] MAGIC = {'K', 'M', 'R', 'P', 'H', 'T', '0', '1'};
    private static final int HEADER = 16;
    private static final int CHUNK = 64 * 1024;
    private static final int TAG = 16;
    public static final int KEY_BYTES = 32;

    private PhotoCrypto() { }

    /** True when the first bytes (at least 8) are those of an encrypted photo. */
    public static boolean isEncrypted(byte[] start, int length) {
        return length >= MAGIC.length
                && Arrays.equals(Arrays.copyOf(start, MAGIC.length), MAGIC);
    }

    public static int magicLength() {
        return MAGIC.length;
    }

    /** Reads the plain stream to its end and writes it encrypted. Neither stream is closed. */
    public static void encrypt(InputStream plain, OutputStream target, byte[] key)
            throws IOException {
        byte[] header = new byte[HEADER];
        System.arraycopy(MAGIC, 0, header, 0, MAGIC.length);
        System.arraycopy(Secrets.random(8), 0, header, MAGIC.length, 8);
        DataOutputStream out = new DataOutputStream(target);
        out.write(header);
        SecretKeySpec spec = new SecretKeySpec(key, "AES");
        byte[] current = new byte[CHUNK];
        byte[] following = new byte[CHUNK];
        int length = fill(plain, current);
        int number = 0;
        while (true) {
            // One chunk of look-ahead tells whether the current one is the last.
            int next = length < CHUNK ? 0 : fill(plain, following);
            boolean last = next == 0;
            byte[] sealed = apply(Cipher.ENCRYPT_MODE, spec, header, number++, last, current,
                    length);
            out.writeByte(last ? 1 : 0);
            out.writeInt(sealed.length);
            out.write(sealed);
            if (last) {
                break;
            }
            byte[] swap = current;
            current = following;
            following = swap;
            length = next;
        }
        out.flush();
    }

    /** Decrypts a whole file. A wrong key, damage or cutting off throws a {@link Failure}. */
    public static void decrypt(InputStream source, OutputStream plain, byte[] key)
            throws IOException {
        DataInputStream in = new DataInputStream(source);
        byte[] header = new byte[HEADER];
        try {
            in.readFully(header);
        } catch (EOFException e) {
            throw damaged();
        }
        if (!isEncrypted(header, HEADER)) {
            throw damaged();
        }
        SecretKeySpec spec = new SecretKeySpec(key, "AES");
        boolean last = false;
        for (int number = 0; !last; number++) {
            byte[] sealed;
            try {
                int flag = in.readUnsignedByte();
                int length = in.readInt();
                if (flag > 1 || length < TAG || length > CHUNK + TAG) {
                    throw damaged();
                }
                last = flag == 1;
                sealed = new byte[length];
                in.readFully(sealed);
            } catch (EOFException e) {
                throw damaged();
            }
            plain.write(apply(Cipher.DECRYPT_MODE, spec, header, number, last, sealed,
                    sealed.length));
        }
        if (in.read() != -1) {
            throw damaged();
        }
    }

    private static int fill(InputStream in, byte[] buffer) throws IOException {
        int total = 0;
        while (total < buffer.length) {
            int read = in.read(buffer, total, buffer.length - total);
            if (read == -1) {
                break;
            }
            total += read;
        }
        return total;
    }

    private static byte[] apply(int mode, SecretKeySpec key, byte[] header, int number,
            boolean last, byte[] data, int length) throws IOException {
        try {
            byte[] nonce = ByteBuffer.allocate(12).put(header, MAGIC.length, 8)
                    .putInt(number).array();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG * 8, nonce));
            cipher.updateAAD(header);
            cipher.updateAAD(new byte[] {(byte) (last ? 1 : 0)});
            return cipher.doFinal(data, 0, length);
        } catch (GeneralSecurityException e) {
            if (mode == Cipher.ENCRYPT_MODE) {
                throw new Failure(Failure.Reason.PROTECT_FAILED, e);
            }
            throw damaged();
        }
    }

    private static Failure damaged() {
        return new Failure(Failure.Reason.PHOTO_DAMAGED);
    }

    /** Fresh random key. */
    public static byte[] newKey() {
        byte[] key = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
