package team.sprintory_backend.task.api;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaskSearchFiltersTest {

    @Test
    void allFiltersAbsentMeansUnfiltered() {
        TaskSearchFilters filters = TaskSearchFilters.fromQuery(null, null, null, null, null, null);
        assertTrue(filters.isUnfiltered());
        assertNull(filters.q());
    }

    @Test
    void blankFiltersAreAbsent() {
        TaskSearchFilters filters = TaskSearchFilters.fromQuery(" ", " ", "\t", null, null, "   ");
        assertTrue(filters.isUnfiltered());
    }

    @Test
    void combinesFiltersWithoutDroppingAny() {
        TaskSearchFilters filters = TaskSearchFilters.fromQuery(
                " PMP-42 ", " bug ", " highest ", 9L, 7L, " backend ");
        assertAll(
                () -> assertEquals("PMP-42", filters.q()),
                () -> assertEquals("BUG", filters.type()),
                () -> assertEquals("HIGHEST", filters.priority()),
                () -> assertEquals(9L, filters.statusId()),
                () -> assertEquals(7L, filters.assigneeId()),
                () -> assertEquals("backend", filters.label()),
                () -> assertFalse(filters.isUnfiltered())
        );
    }

    @Test
    void acceptsEveryTaskType() {
        for (String type : new String[]{"STORY", "TASK", "BUG"}) {
            assertEquals(type, TaskSearchFilters.fromQuery(null, type, null, null, null, null).type());
        }
    }

    @Test
    void acceptsEveryPriority() {
        for (String priority : new String[]{"HIGHEST", "HIGH", "MEDIUM", "LOW", "LOWEST"}) {
            assertEquals(priority,
                    TaskSearchFilters.fromQuery(null, null, priority, null, null, null).priority());
        }
    }

    @Test
    void rejectsUnknownType() {
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, "EPIC", null, null, null, null));
    }

    @Test
    void rejectsUnknownPriority() {
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, "URGENT", null, null, null));
    }

    @Test
    void rejectsZeroOrNegativeStatusId() {
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, 0L, null, null));
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, -2L, null, null));
    }

    @Test
    void rejectsZeroOrNegativeAssigneeId() {
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, null, 0L, null));
        assertThrows(BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, null, -1L, null));
    }

    @Test
    void assigneeListsAreValidatedDeduplicatedAndModeDefaultsOff() {
        var filters = assignees(null, List.of(9L, 7L, 9L), null);
        assertEquals(List.of(7L, 9L), filters.effectiveAssigneeIds());
        assertNull(filters.includeSubtaskAssignees());
        assertFalse(filters.isUnfiltered());
        assertEquals(List.of(7L), assignees(7L, null, true).effectiveAssigneeIds());
        assertTrue(assignees(7L, null, true).includeSubtaskAssignees());
        assertTrue(assignees(null, List.of(), true).isUnfiltered());
        assertNull(assignees(null, List.of(), true).includeSubtaskAssignees());
        assertThrows(BadRequestException.class, () -> assignees(7L, List.of(9L), true));
        assertThrows(BadRequestException.class, () -> assignees(null, List.of(0L), true));
        assertThrows(BadRequestException.class, () -> assignees(null, List.of(-1L), true));
        assertThrows(BadRequestException.class, () -> assignees(null, Arrays.asList(7L, null), true));
    }

    private static TaskSearchFilters assignees(Long legacy, List<Long> ids, Boolean include) {
        return new TaskSearchFilters(null, null, null, null, legacy, null,
                null, null, null, null, null, ids, include);
    }

    @Test
    void labelRemainsFreeTextAndCaseSensitive() {
        TaskSearchFilters filters = TaskSearchFilters.fromQuery(null, null, null, null, null, " R09-Backend ");
        assertEquals("R09-Backend", filters.label());
    }

    @Test
    void queryPreservesCaseAndSpecialCharactersForLiteralMatching() {
        TaskSearchFilters filters = TaskSearchFilters.fromQuery("  PMP_% ", null, null, null, null, null);
        assertEquals("PMP_%", filters.q());
    }
    @Test
    void sprintIdAndNoSprintAreExclusiveAndValidated() {
        var inSprint = TaskSearchFilters.fromQuery(null, null, null, null, null, null, 12L, null);
        assertEquals(12L, inSprint.sprintId());
        assertFalse(inSprint.isUnfiltered());
        var backlog = TaskSearchFilters.fromQuery(null, null, null, null, null, null, null, true);
        assertTrue(backlog.noSprint());
        assertFalse(backlog.isUnfiltered());
        assertThrows(team.sprintory_backend.exceptionHandler.BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, null, null, null, 12L, true));
        assertThrows(team.sprintory_backend.exceptionHandler.BadRequestException.class,
                () -> TaskSearchFilters.fromQuery(null, null, null, null, null, null, -1L, null));
    }

    /** docs/milestones-docs.md §5. */
    @Test
    void milestoneIdAndNoMilestoneAreExclusiveAndValidated() {
        var linked = new TaskSearchFilters(null, null, null, null, null, null, null, null, null, 4L, null);
        assertEquals(4L, linked.milestoneId());
        assertFalse(linked.isUnfiltered());
        var none = new TaskSearchFilters(null, null, null, null, null, null, null, null, null, null, true);
        assertTrue(none.noMilestone());
        assertFalse(none.isUnfiltered());
        assertNull(new TaskSearchFilters(null, null, null, null, null, null, null, null, null, null, false)
                .noMilestone(), "false means no filter");

        var both = assertThrows(team.sprintory_backend.exceptionHandler.BadRequestException.class,
                () -> new TaskSearchFilters(null, null, null, null, null, null, null, null, null, 4L, true));
        assertEquals("Choose milestoneId or noMilestone, not both.", both.getMessage());
        var negative = assertThrows(team.sprintory_backend.exceptionHandler.BadRequestException.class,
                () -> new TaskSearchFilters(null, null, null, null, null, null, null, null, null, 0L, null));
        assertEquals("'milestoneId' must be a positive ID.", negative.getMessage());
    }
}
