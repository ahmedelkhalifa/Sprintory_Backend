package team.sprintory_backend.report.export;

import org.springframework.stereotype.Component;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.concurrent.TimeUnit;

/** Sliding one-minute window per authenticated user. One instance; no state in PostgreSQL. */
@Component
public class ExportRateLimiter {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    private final Map<Long, ArrayDeque<Long>> starts = new HashMap<>();
    private final LongSupplier now;
    public ExportRateLimiter() { this(System::nanoTime); }
    ExportRateLimiter(LongSupplier now) { this.now = now; }
    public synchronized void acquire(Long userId) {
        long current = now.getAsLong();
        starts.values().forEach(q -> { while (!q.isEmpty() && current - q.peekFirst() >= WINDOW) q.removeFirst(); });
        starts.values().removeIf(ArrayDeque::isEmpty);
        var queue = starts.computeIfAbsent(userId, key -> new ArrayDeque<>());
        if (queue.size() >= 10) throw ExportException.tooMany();
        queue.addLast(current);
    }
}
