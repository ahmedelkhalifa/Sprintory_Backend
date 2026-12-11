package team.sprintory_backend.github.exceptions;

/**
 * A webhook delivery without a valid {@code X-Hub-Signature-256}: 401 INVALID_WEBHOOK_SIGNATURE,
 * and nothing is stored (R28, docs/integrations-docs.md §4.1).
 */
public class InvalidWebhookSignatureException extends RuntimeException {

    public InvalidWebhookSignatureException() {
        super("Invalid signature.");
    }
}
