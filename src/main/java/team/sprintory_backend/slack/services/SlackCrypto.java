package team.sprintory_backend.slack.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import team.sprintory_backend.slack.exceptions.SlackException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

@Component
public class SlackCrypto {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec key;
    public SlackCrypto(@Value("${app.slack.encryption-key:}") String encoded) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            bytes = new byte[0];
        }
        key = bytes.length == 32 ?  new SecretKeySpec(bytes, "AES") : null;
        Arrays.fill(bytes, (byte)0);
    }

    boolean configured() {
        return key != null;
    }

    static String state() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String hash(String state) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    String encrypt(String value, String identity) {
        if (!configured()) {
            throw SlackException.unavailable();
        }
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            cipher.updateAAD(identity.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] data = Arrays.copyOf(nonce, nonce.length + encrypted.length);
            System.arraycopy(encrypted, 0, data, nonce.length, encrypted.length);
            return Base64.getEncoder().encodeToString(data);
        } catch (Exception e) {
            throw new IllegalStateException("Slack secret encryption failed");
        }
    }

    String decrypt(String value, String identity) {
        try {
            byte[] data = Base64.getDecoder().decode(value);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, Arrays.copyOfRange(data, 0, 12)));
            cipher.updateAAD(identity.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(Arrays.copyOfRange(data, 12, data.length)), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Slack secret decryption failed");
        }
    }
}
