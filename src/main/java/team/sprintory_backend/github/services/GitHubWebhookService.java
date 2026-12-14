package team.sprintory_backend.github.services;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.github.exceptions.InvalidWebhookSignatureException;
import team.sprintory_backend.github.models.DeliveryStatus;
import team.sprintory_backend.github.repositories.GitHubWebhookDeliveryRepository;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * The inbox of the GitHub integration (R28, docs/integrations-docs.md §4.1–4.2). The webhook
 * endpoint only checks the signature and stores the delivery, so GitHub gets its answer at once;
 * {@link GitHubDeliveryWorker} processes the stored deliveries afterwards. GitHub never retries a
 * failed delivery by itself, which is why the payload is stored before anything else happens.
 */
@Service
@RequiredArgsConstructor
public class GitHubWebhookService {

    private static final Logger log = LoggerFactory.getLogger(GitHubWebhookService.class);

    /** The events the integration handles; every other one (ping, installation, …) is dropped. */
    static final Set<String> HANDLED_EVENTS = Set.of("create", "push", "pull_request");
    static final Duration RETENTION = Duration.ofDays(30);

    private final GitHubWebhookDeliveryRepository deliveries;

    // Not final: @Value on a final field with @RequiredArgsConstructor fails at startup.
    @Value("${app.github.webhook-secret}")
    private String webhookSecret;

    /**
     * One delivery from GitHub. Checks the signature over the exact bytes received, then stores
     * a handled event as PENDING; a delivery id seen before is ignored (criterion 9).
     *
     * @return true when the event is one the integration handles (answer 202), false when it was
     *         dropped (answer 204)
     * @throws InvalidWebhookSignatureException a missing or wrong signature, or no secret
     *         configured; nothing is stored (criterion 8)
     */
    @Transactional
    public boolean receive(String event, String deliveryId, String signature, byte[] body) {
        if (!GitHubSignature.isValid(webhookSecret, body, signature)) {
            log.warn("Rejected a GitHub webhook delivery {} with an invalid signature", deliveryId);
            throw new InvalidWebhookSignatureException();
        }
        if (event == null || !HANDLED_EVENTS.contains(event)) {
            return false;
        }
        if (deliveryId == null || deliveryId.isBlank() || deliveryId.length() > 100) {
            throw new BadRequestException("Missing or invalid X-GitHub-Delivery header.");
        }
        deliveries.insertIfAbsent(deliveryId, event, new String(body, StandardCharsets.UTF_8));
        return true;
    }

    @Transactional(readOnly = true)
    public List<Long> pendingIds(int limit) {
        return deliveries.findIdsByStatus(DeliveryStatus.PENDING, PageRequest.of(0, limit));
    }

    /** Counts a failed attempt; the delivery is retried on the next runs until it is FAILED. */
    @Transactional
    public void markFailed(Long id, String error) {
        deliveries.findById(id).ifPresent(delivery -> {
            delivery.recordFailure(error, Instant.now());
            if (delivery.getStatus() == DeliveryStatus.FAILED) {
                log.warn("Gave up on GitHub delivery {} ({}) after {} attempts: {}",
                        delivery.getDeliveryId(), delivery.getEvent(), delivery.getAttempts(), error);
            } else {
                log.info("GitHub delivery {} failed (attempt {}), retrying: {}",
                        delivery.getDeliveryId(), delivery.getAttempts(), error);
            }
        });
    }

    /**
     * Deliveries are deleted 30 days after they arrived, whatever their state. GitHub offers
     * redelivery for 3 days only, so a deleted id is never sent again.
     */
    @Scheduled(cron = "0 20 4 * * *")
    @Transactional
    public void deleteOld() {
        int deleted = deliveries.deleteReceivedBefore(Instant.now().minus(RETENTION));
        if (deleted > 0) {
            log.info("Deleted {} GitHub webhook deliveries older than {} days", deleted, RETENTION.toDays());
        }
    }
}
