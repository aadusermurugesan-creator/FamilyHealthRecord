package com.tsi.kidsmed.logic;

import java.io.UnsupportedEncodingException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Salted PBKDF2-HMAC-SHA256 and random codes. PBKDF2 is written out here because the platform's
 * SHA-256 variant needs Android 8, and the app supports Android 7.
 */
public final class Secrets {
    public static final int SALT_BYTES = 16;
    /** Letters and digits that are hard to confuse when copied by hand (no 0, O, 1, I). */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Secrets() { }

    public static byte[] random(int count) {
        byte[] bytes = new byte[count];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    public static byte[] pbkdf2(char[] secret, byte[] salt, int iterations, int length) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] key = new String(secret).getBytes("UTF-8");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] result = new byte[length];
            byte[] u = new byte[mac.getMacLength()];
            for (int block = 1, done = 0; done < length; block++) {
                mac.update(salt);
                mac.update(new byte[] {(byte) (block >>> 24), (byte) (block >>> 16),
                        (byte) (block >>> 8), (byte) block});
                mac.doFinal(u, 0);
                byte[] t = u.clone();
                for (int i = 1; i < iterations; i++) {
                    mac.update(u);
                    mac.doFinal(u, 0);
                    for (int j = 0; j < t.length; j++) {
                        t[j] ^= u[j];
                    }
                }
                int copy = Math.min(t.length, length - done);
                System.arraycopy(t, 0, result, done, copy);
                done += copy;
            }
            return result;
        } catch (GeneralSecurityException | UnsupportedEncodingException e) {
            throw new IllegalStateException("PBKDF2 is not available", e);
        }
    }

    /** Comparison that does not reveal how many bytes matched. */
    public static boolean matches(byte[] a, byte[] b) {
        return MessageDigest.isEqual(a, b);
    }

    public static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            text.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        }
        return text.toString();
    }

    public static byte[] unhex(String text) {
        byte[] bytes = new byte[text.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }

    /** A one-time recovery code such as ABCD-EFGH-JKLM (60 random bits). */
    public static String recoveryCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    /** Ignores case, spaces and dashes in a typed recovery code. */
    public static String normalizeCode(String typed) {
        return typed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }
}
