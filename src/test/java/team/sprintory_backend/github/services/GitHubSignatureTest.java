package team.sprintory_backend.github.services;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The webhook signature (docs/integrations-docs.md §4.1), with GitHub's own documented example. */
class GitHubSignatureTest {

    private static final String SECRET = "It's a Secret to Everybody";
    private static final byte[] BODY = "Hello, World!".getBytes(StandardCharsets.UTF_8);
    private static final String SIGNATURE =
            "sha256=757107ea0eb2509fc211221cce984b8a37570b6d7586c22c46f4379c8b043e17";

    @Test
    void acceptsTheCorrectSignature() {
        assertTrue(GitHubSignature.isValid(SECRET, BODY, SIGNATURE));
    }

    @Test
    void refusesAWrongBodyAMissingSignatureAndAMissingSecret() {
        assertFalse(GitHubSignature.isValid(SECRET, "Hello, World?".getBytes(StandardCharsets.UTF_8), SIGNATURE));
        assertFalse(GitHubSignature.isValid(SECRET, BODY, null));
        assertFalse(GitHubSignature.isValid(SECRET, BODY, "sha256=not-hex"));
        assertFalse(GitHubSignature.isValid("", BODY, SIGNATURE));
    }
}
