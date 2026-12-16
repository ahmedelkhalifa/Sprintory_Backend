package team.sprintory_backend.slack.services;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team.sprintory_backend.slack.repositories.SlackStore;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** A dedicated bounded single worker keeps slow Slack calls off the shared Spring scheduler. */
@Component
@ConditionalOnProperty(name = "app.slack.worker-enabled", havingValue = "true", matchIfMissing = true)
public class SlackWorker {
    private static final Logger log = LoggerFactory.getLogger(SlackWorker.class);
    private final SlackStore store;
    private final SlackDelivery delivery;
    private final SlackClient client;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "slack-delivery");
        t.setDaemon(true);
        return t;
    });
    public SlackWorker(SlackStore store, SlackDelivery delivery, SlackClient client) {
        this.store = store;
        this.delivery = delivery;
        this.client = client;
    }

    @Scheduled(fixedDelay = 1000, initialDelay = 10000)
    public void sendDue() {
        if (!client.configured() || !running.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    runBatch();
                } catch (RuntimeException e) {
                    log.warn("Slack delivery poll failed");
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException e) {
            running.set(false);
            log.warn("Slack delivery executor unavailable");
        }
    }

    void runBatch() {
        int sent = 0;
        for (Long id:store.due()) {
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
            try {
                if (delivery.deliver(id) && ++sent >= 20) {
                    break;
                }
            } catch (RuntimeException e) {
                log.warn("Slack delivery job {} failed; claim will expire", id);
            }
        }
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    public void cleanup() {
        try {
            store.cleanup();
        } catch (RuntimeException e) {
            log.warn("Slack queue cleanup failed");
        }
    }

    @PreDestroy
    public void stop() {
        executor.shutdownNow();
    }
}
