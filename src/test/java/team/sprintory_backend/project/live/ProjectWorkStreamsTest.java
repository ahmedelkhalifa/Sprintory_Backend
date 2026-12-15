package team.sprintory_backend.project.live;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectWorkStreamsTest {
    static class RecordingEmitter extends SseEmitter {
        final List<String> sent = new ArrayList<>();
        boolean closed;
        @Override public void send(SseEventBuilder event) {
            StringBuilder text = new StringBuilder();
            event.build().forEach(part -> text.append(part.getData()));
            sent.add(text.toString());
        }
        @Override public void complete() { closed = true; }
    }

    private final ProjectWorkStreamAccess access = mock(ProjectWorkStreamAccess.class);
    private final ProjectWorkStreams streams = new ProjectWorkStreams(access) {
        @Override SseEmitter newEmitter() { return new RecordingEmitter(); }
    };

    @Test void invalidationIsProjectScopedAndAccessIsRechecked() {
        var first = (RecordingEmitter) streams.subscribe(1, 10);
        var second = (RecordingEmitter) streams.subscribe(2, 10);
        streams.invalidate(1);
        assertTrue(first.sent.get(1).contains("event:work-changed"));
        assertEquals(1, second.sent.size());
        doThrow(new ResourceNotFoundException("Project not found.")).when(access).require(1, 10);
        streams.invalidate(1);
        assertTrue(first.sent.get(2).contains("event:access-revoked"));
        assertTrue(first.closed);
        streams.invalidate(1);
        assertEquals(3, first.sent.size());
        assertFalse(second.closed);
    }

    @Test void refusesUnauthorizedAndCapsStreams() {
        doThrow(new ResourceNotFoundException("Project not found.")).when(access).require(3, 10);
        assertThrows(ResourceNotFoundException.class, () -> streams.subscribe(3, 10));
        var oldest = (RecordingEmitter) streams.subscribe(1, 10);
        for (int i = 0; i < 5; i++) streams.subscribe(1, 10);
        assertTrue(oldest.closed);
    }
}
