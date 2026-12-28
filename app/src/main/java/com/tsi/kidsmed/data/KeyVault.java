package com.tsi.kidsmed.data;

import com.tsi.kidsmed.logic.Failure;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import com.tsi.kidsmed.logic.Secrets;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts a small secret with a key that stays inside the Android Keystore. */
final class KeyVault {
    private static final String STORE = "AndroidKeyStore";
    private static final String ALIAS = "automatic_backup";
    private static final String CIPHER = "AES/GCM/NoPadding";

    private KeyVault() { }

    /** Returns "iv:ciphertext" in hex. */
    static String seal(byte[] secret) throws IOException {
        try {
            KeyGenerator generator =
                    KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE);
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, generator.generateKey());
            byte[] sealed = cipher.doFinal(secret);
            return Secrets.hex(cipher.getIV()) + ":" + Secrets.hex(sealed);
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new Failure(Failure.Reason.KEY_PROTECT, e);
        }
    }

    static byte[] open(String sealed) throws IOException {
        try {
            KeyStore store = KeyStore.getInstance(STORE);
            store.load(null);
            SecretKey key = (SecretKey) store.getKey(ALIAS, null);
            String[] parts = sealed.split(":");
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key,
                    new GCMParameterSpec(128, Secrets.unhex(parts[0])));
            return cipher.doFinal(Secrets.unhex(parts[1]));
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new Failure(Failure.Reason.KEY_UNREADABLE, e);
        }
    }

    static void forget() {
        try {
            KeyStore store = KeyStore.getInstance(STORE);
            store.load(null);
            store.deleteEntry(ALIAS);
        } catch (GeneralSecurityException | IOException ignored) {
            // A left-over key protects nothing once the settings are cleared.
        }
    }
}
