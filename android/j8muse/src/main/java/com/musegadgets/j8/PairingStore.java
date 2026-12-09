package com.musegadgets.j8;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

final class PairingStore {
    private static final String KEY = "muse-j8-pairing";
    private final AtomicFile pairing;

    PairingStore(Context context) {
        pairing = new AtomicFile(new File(context.getNoBackupFilesDir(), "pairing.gcm"));
    }

    boolean exists() { return pairing.getBaseFile().exists(); }

    boolean erase() {
        pairing.delete();
        return !exists();
    }

    boolean write(byte[] access, byte[] refresh, byte[] proof) {
        FileOutputStream output = null;
        try {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            SecretKey key = (SecretKey)store.getKey(KEY, null);
            if (key == null) {
                KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
                generator.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT
                        | KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
                key = generator.generateKey();
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream fields = new DataOutputStream(raw);
            fields.writeInt(access.length);
            fields.write(access);
            fields.writeInt(refresh.length);
            fields.write(refresh);
            fields.write(proof);
            byte[] plaintext = raw.toByteArray();
            byte[] ciphertext;
            try { ciphertext = cipher.doFinal(plaintext); }
            finally { java.util.Arrays.fill(plaintext, (byte)0); }
            output = pairing.startWrite();
            output.write(cipher.getIV().length);
            output.write(cipher.getIV());
            output.write(ciphertext);
            output.getFD().sync();
            pairing.finishWrite(output);
            return exists();
        } catch (Exception error) {
            if (output != null) pairing.failWrite(output);
            return false;
        }
    }
}
