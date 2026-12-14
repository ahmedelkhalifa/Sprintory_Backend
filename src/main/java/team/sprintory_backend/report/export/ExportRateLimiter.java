package team.sprintory_backend.report.export;

import org.springframework.stereotype.Component;
import team.sprintory_backend.common.SlidingWindowRateLimiter;

import java.time.Duration;
import java.util.function.LongSupplier;

/** 10 exports per user in any sliding minute. One instance; no state in PostgreSQL. */
@Component
public class ExportRateLimiter {
    private final SlidingWindowRateLimiter window;
    public ExportRateLimiter() { this(System::nanoTime); }
    ExportRateLimiter(LongSupplier now) { this.window = new SlidingWindowRateLimiter(10, Duration.ofMinutes(1), now); }
    public void acquire(Long userId) {
        if (!window.tryAcquire(userId)) throw ExportException.tooMany();
    }
}
