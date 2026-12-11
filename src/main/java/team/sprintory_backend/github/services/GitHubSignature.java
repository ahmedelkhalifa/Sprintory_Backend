package team.sprintory_backend.github.services;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Checks GitHub's webhook signature (R28, docs/integrations-docs.md §4.1): the header
 * {@code X-Hub-Signature-256: sha256=<hex>} is the HMAC-SHA256 of the raw request body, keyed with
 * the app's webhook secret. Pure, no Spring.
 */
public final class GitHubSignature {

    private static final String PREFIX = "sha256=";

    private GitHubSignature() {
    }

    /**
     * True only when the header holds the body's HMAC under this secret. The body must be the
     * exact bytes received, before any JSON parsing. The comparison takes the same time however
     * many bytes match, so the signature cannot be guessed byte by byte. A blank secret (not
     * configured), a missing header or a malformed one gives false.
     */
    public static boolean isValid(String secret, byte[] body, String header) {
        if (secret == null || secret.isBlank() || body == null
                || header == null || !header.startsWith(PREFIX)) {
            return false;
        }
        byte[] received;
        try {
            received = HexFormat.of().parseHex(header.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return false;
        }
        return MessageDigest.isEqual(hmac(secret, body), received);
    }

    private static byte[] hmac(String secret, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }
}
