package team.sprintory_backend.slack.services;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** File delivery uses the project-file storage adapter; webhook delivery remains independent. */
@Component
@ConditionalOnProperty(name = "app.slack.worker-enabled", havingValue = "true", matchIfMissing = true)
public class SlackFileWorker {
    private static final Logger log = LoggerFactory.getLogger(SlackFileWorker.class);
    private final SlackFileQueue queue;
    private final SlackFileDelivery delivery;
    private final SlackClient client;
    private final SlackProjectFileSource source;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "slack-file-delivery");
        t.setDaemon(true);
        return t;
    });
    public SlackFileWorker(SlackFileQueue queue, SlackFileDelivery delivery, SlackClient client, SlackProjectFileSource source) {
        this.queue = queue;
        this.delivery = delivery;
        this.client = client;
        this.source = source;
    }

    @Scheduled(fixedDelay = 1000, initialDelay = 10000)
    public void poll() {
        if (!client.configured() || !running.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    int delivered = 0;
                    for (long id:queue.due()) {
                        if (Thread.currentThread().isInterrupted()) {
                            break;
                        }
                        try {
                            if (delivery.deliver(id, source) && ++delivered >= 5) {
                                break;
                            }
                        } catch (RuntimeException e) {
                            log.warn("Slack file delivery job {} failed; claim will expire", id);
                        }
                    }
                } catch (RuntimeException e) {
                    log.warn("Slack file delivery poll failed");
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException e) {
            running.set(false);
            log.warn("Slack file delivery executor unavailable");
        }
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    public void cleanup() {
        try {
            queue.cleanup();
        } catch (RuntimeException e) {
            log.warn("Slack file queue cleanup failed");
        }
    }

    @PreDestroy
    public void stop() {
        executor.shutdownNow();
    }
}
