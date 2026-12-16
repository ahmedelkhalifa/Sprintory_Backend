package team.sprintory_backend.project.live;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** No network writes from the action transaction. The PostgreSQL listener calls invalidate. */
@Service
@RequiredArgsConstructor
public class ProjectWorkStreams {
    static final int MAX_PER_USER = 5;
    static final int MAX_STREAMS = 200;
    private final ProjectWorkStreamAccess access;
    private final Map<SseEmitter, Subscription> streams = new LinkedHashMap<>();
    private record Subscription(long projectId, long userId, SseEmitter emitter) {}

    public SseEmitter subscribe(long projectId, long userId) {
        access.require(projectId, userId);
        SseEmitter emitter = newEmitter();
        var subscription = new Subscription(projectId, userId, emitter);
        emitter.onCompletion(() -> remove(emitter));
        emitter.onError(error -> remove(emitter));
        emitter.onTimeout(() -> close(emitter));
        List<SseEmitter> evicted = new ArrayList<>();
        synchronized (streams) {
            var mine = streams.values().stream().filter(s -> s.userId == userId).toList();
            if (mine.size() >= MAX_PER_USER) evicted.add(mine.get(0).emitter);
            evicted.forEach(streams::remove);
            if (streams.size() >= MAX_STREAMS) {
                SseEmitter oldest = streams.keySet().iterator().next();
                streams.remove(oldest);
                evicted.add(oldest);
            }
            streams.put(emitter, subscription);
        }
        evicted.forEach(this::close);
        send(subscription, SseEmitter.event().reconnectTime(3000).comment("connected"));
        return emitter;
    }

    SseEmitter newEmitter() { return new SseEmitter(600_000L); }

    private List<Subscription> snapshot() {
        synchronized (streams) { return List.copyOf(streams.values()); }
    }

    public void invalidate(long projectId) {
        snapshot().stream().filter(s -> s.projectId == projectId).forEach(s -> checkedSend(s, false));
    }

    public void invalidateAll() { snapshot().forEach(s -> checkedSend(s, false)); }
    public void heartbeat() { snapshot().forEach(s -> checkedSend(s, true)); }
    public void closeAll() { snapshot().forEach(s -> close(s.emitter)); }

    private void checkedSend(Subscription s, boolean heartbeat) {
        try {
            access.require(s.projectId, s.userId);
        } catch (ResourceNotFoundException | AccessDeniedException denied) {
            send(s, SseEmitter.event().name("access-revoked").data(Map.of()));
            close(s.emitter);
            return;
        } catch (RuntimeException unavailable) {
            close(s.emitter); // fail closed when access cannot be checked
            return;
        }
        send(s, heartbeat ? SseEmitter.event().comment("keep-alive")
                : SseEmitter.event().name("work-changed").data(Map.of()));
    }

    private void send(Subscription s, SseEmitter.SseEventBuilder event) {
        try { s.emitter.send(event); } catch (Exception broken) { close(s.emitter); }
    }

    private void remove(SseEmitter emitter) {
        synchronized (streams) { streams.remove(emitter); }
    }

    private void close(SseEmitter emitter) {
        remove(emitter);
        try { emitter.complete(); } catch (RuntimeException ignored) { /* already closed */ }
    }
}
