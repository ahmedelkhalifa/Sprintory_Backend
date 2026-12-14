package team.sprintory_backend.github.services;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Processes the stored GitHub webhook deliveries every 5 seconds, oldest first (R28,
 * docs/integrations-docs.md §4.2). Each delivery runs in its own transaction, so one failing
 * delivery never stops the others; a failure is counted in a separate transaction and retried on
 * the next runs, up to {@code GitHubWebhookDelivery.MAX_ATTEMPTS}. One backend instance, and a
 * fixed delay: two runs never overlap.
 */
@Component
@RequiredArgsConstructor
public class GitHubDeliveryWorker {

    static final int BATCH_SIZE = 50;

    private final GitHubWebhookService webhooks;
    private final GitHubEventProcessor processor;

    @Scheduled(fixedDelay = 5_000, initialDelay = 10_000)
    public void processPending() {
        for (Long id : webhooks.pendingIds(BATCH_SIZE)) {
            try {
                processor.process(id);
            } catch (RuntimeException e) {
                webhooks.markFailed(id, e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
    }
}
