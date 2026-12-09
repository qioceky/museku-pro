package id.museku.pro;

import android.util.Base64;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Enkripsi berkas ekspor sesi: PBKDF2-HMAC-SHA256 + AES-256-GCM, amplop JSON. */
public final class SessionCrypto {
    private static final int ITERATIONS = 120_000;
    private SessionCrypto() {}

    private static SecretKeySpec key(char[] password, byte[] salt, int iterations) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        return new SecretKeySpec(raw, "AES");
    }

    public static JSONObject encrypt(String plainJson, char[] password) throws Exception {
        SecureRandom rnd = new SecureRandom();
        byte[] salt = new byte[16]; rnd.nextBytes(salt);
        byte[] iv = new byte[12]; rnd.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), new GCMParameterSpec(128, iv));
        byte[] data = cipher.doFinal(plainJson.getBytes(StandardCharsets.UTF_8));
        JSONObject o = new JSONObject();
        o.put("app", "MuseKu Pro");
        o.put("version", 2);
        o.put("encrypted", true);
        o.put("kdf", "PBKDF2WithHmacSHA256");
        o.put("iterations", ITERATIONS);
        o.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        o.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        o.put("data", Base64.encodeToString(data, Base64.NO_WRAP));
        return o;
    }

    public static String decrypt(JSONObject envelope, char[] password) throws Exception {
        byte[] salt = Base64.decode(envelope.optString("salt", ""), Base64.DEFAULT);
        byte[] iv = Base64.decode(envelope.optString("iv", ""), Base64.DEFAULT);
        byte[] data = Base64.decode(envelope.optString("data", ""), Base64.DEFAULT);
        int iterations = envelope.optInt("iterations", ITERATIONS);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
    }
}
