package team.sprintory_backend.github.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * A webhook delivery as GitHub sent it: the inbox of the GitHub integration (R28,
 * docs/integrations-docs.md §4.2). Inserted by the endpoint ({@code insertIfAbsent}, so a
 * repeated {@code X-GitHub-Delivery} id is a no-op), processed later by the worker. Deleted 30
 * days after it arrived. {@code lastError} holds an exception message, never the payload.
 */
@Entity
@Table(name = "github_webhook_deliveries")
@Getter
@NoArgsConstructor
public class GitHubWebhookDelivery {

    /** Attempts before a delivery is given up as FAILED. */
    public static final int MAX_ATTEMPTS = 5;
    public static final int ERROR_MAX = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "delivery_id", nullable = false, updatable = false, length = 100)
    private String deliveryId;

    /** {@code X-GitHub-Event}: create, push or pull_request. */
    @Column(nullable = false, updatable = false, length = 40)
    private String event;

    /** The raw JSON body. */
    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DeliveryStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = ERROR_MAX)
    private String lastError;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    /** PROCESSED or IGNORED: the work is done. */
    public void finish(DeliveryStatus outcome, Instant now) {
        status = outcome;
        processedAt = now;
    }

    /** Counts a failed attempt; after {@link #MAX_ATTEMPTS} the delivery is FAILED for good. */
    public void recordFailure(String error, Instant now) {
        attempts++;
        lastError = (error == null || error.length() <= ERROR_MAX) ? error : error.substring(0, ERROR_MAX);
        if (attempts >= MAX_ATTEMPTS) {
            finish(DeliveryStatus.FAILED, now);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GitHubWebhookDelivery other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
