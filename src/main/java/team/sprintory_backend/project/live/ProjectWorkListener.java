package team.sprintory_backend.project.live;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.HashSet;
import java.util.Set;

/** One LISTEN connection per instance; PostgreSQL fans committed invalidations out to all instances. */
@Component
@RequiredArgsConstructor
public class ProjectWorkListener {
    private static final Logger log = LoggerFactory.getLogger(ProjectWorkListener.class);
    private final DataSource dataSource;
    private final ProjectWorkStreams streams;
    private volatile boolean running;
    private Thread thread;

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::listen, "project-work-listener");
        thread.setDaemon(true);
        thread.start();
    }

    private void listen() {
        while (running) {
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(true);
                try (var statement = connection.createStatement()) {
                    statement.execute("LISTEN sprintory_work_changed");
                }
                try {
                    PGConnection pg = connection.unwrap(PGConnection.class);
                    streams.invalidateAll(); // close the gap while disconnected
                    long lastHeartbeat = System.nanoTime();
                    while (running) {
                        PGNotification[] notifications = pg.getNotifications(1000);
                        Set<Long> projects = new HashSet<>();
                        if (notifications != null) for (PGNotification n : notifications) {
                            try { projects.add(Long.parseLong(n.getParameter())); }
                            catch (NumberFormatException ignored) { /* ignore unexpected payload */ }
                        }
                        projects.forEach(streams::invalidate);
                        if (System.nanoTime() - lastHeartbeat >= 25_000_000_000L) {
                            streams.heartbeat();
                            lastHeartbeat = System.nanoTime();
                        }
                    }
                } finally {
                    // A pooled physical connection must not retain the LISTEN registration.
                    try (var statement = connection.createStatement()) { statement.execute("UNLISTEN *"); }
                }
            } catch (Exception unavailable) {
                streams.closeAll();
                if (running) log.warn("Project work stream listener disconnected; retrying: {}", unavailable.getClass().getSimpleName());
                try { Thread.sleep(2000); }
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); return; }
            }
        }
    }

    @PreDestroy
    public synchronized void stop() {
        running = false;
        if (thread != null) thread.interrupt();
        streams.closeAll();
    }
}
