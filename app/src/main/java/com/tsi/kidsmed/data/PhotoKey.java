package com.tsi.kidsmed.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;

import com.tsi.kidsmed.logic.Failure;
import com.tsi.kidsmed.logic.PhotoCrypto;
import com.tsi.kidsmed.logic.PhotoMigration;
import com.tsi.kidsmed.logic.Secrets;

import java.io.File;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The key that encrypts the stored photos. It is 32 random bytes made once per install. The bytes
 * are kept only in wrapped form: encrypted by an AES key that lives inside the Android Keystore
 * and cannot be taken out of it. Backups do not contain this key (they hold plain photos under
 * the backup password), so a new phone simply makes its own.
 *
 * <p>If the wrapping key is gone (for example after a factory reset restored the app data but not
 * the Keystore) the photos cannot be read. Then this class fails and never makes a new key while
 * encrypted photos exist, so that the files are not buried under another key by mistake and
 * nothing is deleted.
 */
final class PhotoKey {
    private static final String STORE = "AndroidKeyStore";
    private static final String ALIAS = "photo_key_wrap";
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final String PREFS = "photokey";
    private static byte[] cached;
    /** The key a restore has prepared and not yet adopted. */
    private static byte[] replacement;

    private PhotoKey() { }

    /** The photo key; creates it on first use. Throws a {@link Failure} when it is unusable. */
    static synchronized byte[] get(Context context) throws IOException {
        if (cached != null) {
            return cached;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String wrapped = prefs.getString("wrapped", "");
        Failure problem = null;
        if (!wrapped.isEmpty()) {
            try {
                cached = unwrap(wrapped);
                if (prefs.contains("pending")) {
                    // Left by a restore that did not finish; the key in use works.
                    prefs.edit().remove("pending").commit();
                }
                return cached;
            } catch (Failure e) {
                problem = e;
            }
        }
        // A restore that had to replace a lost key keeps the new one here until it is done.
        String pending = prefs.getString("pending", "");
        if (!pending.isEmpty()) {
            try {
                byte[] key = unwrap(pending);
                commit(prefs.edit().putString("wrapped", pending).putString("wrapped_lost", wrapped)
                        .remove("pending"));
                cached = key;
                return key;
            } catch (Failure e) {
                problem = e;
            }
        }
        if (hasEncryptedPhotos(PhotoStore.directory(context))) {
            // Never a new key over photos that this key may still open: nothing is destroyed.
            throw problem != null ? problem : new Failure(Failure.Reason.PHOTO_KEY_LOST);
        }
        // First use, or the key is gone and no encrypted photo is left that it could open.
        byte[] key = PhotoCrypto.newKey();
        String sealed = wrapRepairing(key);
        // Prove that it can be read back before anything is encrypted with it.
        if (!Arrays.equals(unwrap(sealed), key)) {
            throw new Failure(Failure.Reason.PHOTO_KEY_LOST);
        }
        commit(prefs.edit().putString("wrapped", sealed).putString("wrapped_lost", wrapped));
        cached = key;
        return key;
    }

    /**
     * For a restore on a phone whose photo key is gone: the restored photos get a new key that is
     * written down as "pending", and becomes the key in use only in {@link #adopt}, after the
     * restored data has replaced the old. The old encrypted photos cannot be opened anyway.
     */
    static synchronized byte[] prepareReplacement(Context context) throws IOException {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        byte[] key = PhotoCrypto.newKey();
        String sealed = wrapRepairing(key);
        if (!Arrays.equals(unwrap(sealed), key)) {
            throw new Failure(Failure.Reason.PHOTO_KEY_LOST);
        }
        commit(prefs.edit().putString("pending", sealed));
        replacement = key;
        return key;
    }

    /** The restore is complete: the replacement key is now the key in use. Never throws. */
    static synchronized void adopt(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String pending = prefs.getString("pending", "");
        if (pending.isEmpty() || replacement == null) {
            return;
        }
        boolean saved = prefs.edit().putString("wrapped", pending)
                .putString("wrapped_lost", prefs.getString("wrapped", ""))
                .remove("pending").commit();
        // If this could not be written, "pending" stays and get() adopts it at the next start.
        cached = replacement;
        replacement = null;
        if (!saved) {
            Log.e("PhotoKey", "Could not store the replacement key; it stays pending");
        }
    }

    private static void commit(SharedPreferences.Editor edit) throws IOException {
        if (!edit.commit()) {
            // Photos must never be encrypted with a key that was not stored.
            throw new Failure(Failure.Reason.PHOTO_NOT_SAVED);
        }
    }

    /** Wraps the key; if the wrapping key in the Keystore is unusable, a new one replaces it. */
    private static String wrapRepairing(byte[] key) throws IOException {
        try {
            return wrap(key);
        } catch (Failure e) {
            forgetWrapper();
            return wrap(key);
        }
    }

    private static void forgetWrapper() {
        try {
            KeyStore store = KeyStore.getInstance(STORE);
            store.load(null);
            store.deleteEntry(ALIAS);
        } catch (GeneralSecurityException | IOException | RuntimeException ignored) {
            // wrap() reports it if a new wrapping key cannot be made.
        }
    }

    private static boolean hasEncryptedPhotos(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && PhotoMigration.isEncrypted(file)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns "iv:ciphertext" in hex. */
    private static String wrap(byte[] key) throws IOException {
        try {
            KeyStore store = KeyStore.getInstance(STORE);
            store.load(null);
            SecretKey wrapper;
            if (store.containsAlias(ALIAS)) {
                wrapper = (SecretKey) store.getKey(ALIAS, null);
            } else {
                KeyGenerator generator =
                        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE);
                generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build());
                wrapper = generator.generateKey();
            }
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, wrapper);
            byte[] sealed = cipher.doFinal(key);
            return Secrets.hex(cipher.getIV()) + ":" + Secrets.hex(sealed);
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            throw new Failure(Failure.Reason.PHOTO_KEY_LOST, e);
        }
    }

    private static byte[] unwrap(String wrapped) throws IOException {
        try {
            KeyStore store = KeyStore.getInstance(STORE);
            store.load(null);
            SecretKey wrapper = (SecretKey) store.getKey(ALIAS, null);
            if (wrapper == null) {
                throw new Failure(Failure.Reason.PHOTO_KEY_LOST);
            }
            String[] parts = wrapped.split(":");
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, wrapper,
                    new GCMParameterSpec(128, Secrets.unhex(parts[0])));
            return cipher.doFinal(Secrets.unhex(parts[1]));
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            throw new Failure(Failure.Reason.PHOTO_KEY_LOST, e);
        }
    }
}
