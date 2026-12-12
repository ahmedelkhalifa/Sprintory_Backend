package team.sprintory_backend.common;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * At most {@code limit} calls per key in any sliding window, kept in memory (one backend
 * instance, no state in PostgreSQL). Used by report exports (per user) and calendar feed
 * downloads (per token). Keys without a call in the window are dropped, so memory stays bounded.
 */
public class SlidingWindowRateLimiter {

    private final int limit;
    private final long windowNanos;
    private final LongSupplier nanoClock;
    private final Map<Object, ArrayDeque<Long>> calls = new HashMap<>();

    public SlidingWindowRateLimiter(int limit, Duration window) {
        this(limit, window, System::nanoTime);
    }

    public SlidingWindowRateLimiter(int limit, Duration window, LongSupplier nanoClock) {
        this.limit = limit;
        this.windowNanos = window.toNanos();
        this.nanoClock = nanoClock;
    }

    /** Counts the call and returns true, or returns false (and counts nothing) when over the limit. */
    public synchronized boolean tryAcquire(Object key) {
        long now = nanoClock.getAsLong();
        calls.values().forEach(queue -> {
            while (!queue.isEmpty() && now - queue.peekFirst() >= windowNanos) queue.removeFirst();
        });
        calls.values().removeIf(ArrayDeque::isEmpty);
        ArrayDeque<Long> queue = calls.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        if (queue.size() >= limit) {
            return false;
        }
        queue.addLast(now);
        return true;
    }
}
