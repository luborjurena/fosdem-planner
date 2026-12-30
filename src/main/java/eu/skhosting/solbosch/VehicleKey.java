package eu.skhosting.solbosch;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class VehicleKey {
    private final String alias;
    private static final String MODE = "AES/GCM/NoPadding";
    private final SharedPreferences prefs;

    VehicleKey(SharedPreferences prefs, VehicleProvider provider) {
        this.prefs = prefs;
        alias = provider.keyAlias;
    }

    boolean exists() { return prefs.contains(alias); }

    private SecretKey key(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey key = (SecretKey) store.getKey(alias, null);
        if (key != null || !create) return key;
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    void save(String value) throws Exception {
        Cipher cipher = Cipher.getInstance(MODE);
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        prefs.edit().putString(alias, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                .putString(alias+".iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)).apply();
    }

    String read() throws Exception {
        Cipher cipher = Cipher.getInstance(MODE);
        byte[] iv = Base64.decode(prefs.getString(alias+".iv",""), Base64.NO_WRAP);
        cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(Base64.decode(prefs.getString(alias,""), Base64.NO_WRAP)),
                StandardCharsets.UTF_8);
    }

    void remove() {
        prefs.edit().remove(alias).remove(alias+".iv").apply();
    }
}
