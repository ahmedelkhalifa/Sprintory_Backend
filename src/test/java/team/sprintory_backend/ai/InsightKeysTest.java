package team.sprintory_backend.ai;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.ai.engine.InsightKeys;
import team.sprintory_backend.ai.models.*;

import static org.junit.jupiter.api.Assertions.*;

class InsightKeysTest {
    @Test
    void factsAndVersionChangeKeyButLabelsDoNot() {
        var subject = new InsightSubject(SubjectType.TASK, 42, "Original");
        var renamed = new InsightSubject(SubjectType.TASK, 42, "Renamed");
        String key = InsightKeys.create(InsightType.PRIORITY, subject, 7, "priority-v1", "blockers=2");
        assertTrue(InsightKeys.valid(key));
        assertEquals(key, InsightKeys.create(InsightType.PRIORITY, renamed, 7, "priority-v1", "blockers=2"));
        assertNotEquals(key, InsightKeys.create(InsightType.PRIORITY, subject, 7, "priority-v1", "blockers=3"));
        assertNotEquals(key, InsightKeys.create(InsightType.PRIORITY, subject, 7, "priority-v2", "blockers=2"));
        assertNotEquals(key, InsightKeys.create(InsightType.PRIORITY, subject, 8, "priority-v1", "blockers=2"));
        assertFalse(InsightKeys.valid(key + "/"));
    }

    @Test
    void sourceCannotEscapeToExternalOrTraversalPath() {
        assertThrows(IllegalArgumentException.class, () -> new InsightSource(SourceType.TASK, 1, "Task", "//evil.test"));
        assertThrows(IllegalArgumentException.class, () -> new InsightSource(SourceType.TASK, 1, "Task", "/workspaces/../secret"));
        assertThrows(IllegalArgumentException.class, () -> new InsightSource(SourceType.TASK, 1, "Task", "/workspaces/%2e%2e/secret"));
    }
}
