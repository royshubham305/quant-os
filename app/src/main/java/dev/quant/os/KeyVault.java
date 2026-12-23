package dev.quant.os;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Small secrets (the agent's API key), encrypted with a key that never leaves
 * the Android Keystore. Copying the app's files does not reveal them.
 */
final class KeyVault {
    private static final String TAG = "QuantOS";
    private static final String STORE = "AndroidKeyStore";
    private static final String ALIAS = "quant-vault";
    private static final String CIPHER = "AES/GCM/NoPadding";

    private KeyVault() {
    }

    /** An empty value deletes the secret. False means nothing was stored. */
    static synchronized boolean set(Context c, String name, String value) {
        SharedPreferences.Editor edit = prefs(c).edit();
        if (value == null || value.isEmpty()) return edit.remove(name).commit();
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, key());
            /* Binds the value to its name, so entries cannot be swapped. */
            cipher.updateAAD(name.getBytes("UTF-8"));
            byte[] sealed = cipher.doFinal(value.getBytes("UTF-8"));
            return edit.putString(name, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                    + ":" + Base64.encodeToString(sealed, Base64.NO_WRAP)).commit();
        } catch (Exception e) {
            Log.e(TAG, "secret not stored: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** Empty when there is no secret, or when it can no longer be opened. */
    static synchronized String get(Context c, String name) {
        String stored = prefs(c).getString(name, null);
        if (stored == null) return "";
        try {
            String[] parts = stored.split(":", 2);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key(),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            cipher.updateAAD(name.getBytes("UTF-8"));
            return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) {
            Log.e(TAG, "secret not readable: " + e.getClass().getSimpleName());
            return "";
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("vault", Context.MODE_PRIVATE);
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance(STORE);
        store.load(null);
        SecretKey existing = (SecretKey) store.getKey(ALIAS, null);
        if (existing != null) return existing;
        KeyGenerator maker = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE);
        maker.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return maker.generateKey();
    }
}
