package team.sprintory_backend.report.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.report.dto.ReportTask;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.dto.SprintReportResponse.Amount;
import team.sprintory_backend.report.dto.SprintTaskRow;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintCommitment;
import team.sprintory_backend.sprint.models.SprintOutcome;
import team.sprintory_backend.sprint.models.SprintScopeChange;
import team.sprintory_backend.sprint.models.SprintStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static team.sprintory_backend.sprint.models.SprintOutcome.Result.CARRIED_OVER;
import static team.sprintory_backend.sprint.models.SprintOutcome.Result.DONE;
import static team.sprintory_backend.sprint.models.SprintScopeChange.Action.ADDED;
import static team.sprintory_backend.sprint.models.SprintScopeChange.Action.REMOVED;

/** docs/reports-docs.md §5. */
class SprintReportCalculatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private Sprint sprint;
    private final Map<Long, ReportTask> tasks = new HashMap<>();

    @BeforeEach
    void setUp() {
        Project project = Project.builder().id(10L).name("Scrum").key("SPR").template(ProjectTemplate.SCRUM).build();
        sprint = new Sprint(project, 1, "SPR Sprint 1", "Goal", null, LocalDate.of(2026, 11, 23),
                LocalDate.of(2026, 12, 6));
        sprint.setId(20L);
        sprint.setStatus(SprintStatus.COMPLETED);
        sprint.setCompletedAt(Instant.parse("2026-12-06T16:00:00Z"));
    }

    private void task(long id, Integer currentEstimate) {
        tasks.put(id, new ReportTask(id, "SPR-" + id, "Task " + id, currentEstimate, null, null, false));
    }

    private SprintCommitment committed(long id, Integer estimate) {
        return new SprintCommitment(sprint, id, "SPR-" + id, estimate, (int) id);
    }

    private SprintOutcome outcome(long id, Integer estimate, SprintOutcome.Result result) {
        return new SprintOutcome(sprint, id, "SPR-" + id, estimate, result, null, (int) id);
    }

    private SprintScopeChange change(long id, SprintScopeChange.Action action) {
        return new SprintScopeChange(sprint, id, "SPR-" + id, action, 1L);
    }

    /** 26 points committed: 13 + 7 done, 6 carried over. */
    private SprintReportResponse closedWith26Committed(List<SprintScopeChange> changes) {
        return SprintReportCalculator.build(sprint,
                List.of(committed(1, 13), committed(2, 7), committed(3, 6)), changes,
                List.of(outcome(1, 13, DONE), outcome(2, 7, DONE), outcome(3, 6, CARRIED_OVER)),
                List.of(), tasks, TODAY);
    }

    @Test
    void completionIsCompletedOverCommitted() {
        // AC 18: 26 committed, 20 completed = 77 %.
        task(1, 13);
        task(2, 7);
        task(3, 6);
        SprintReportResponse report = closedWith26Committed(List.of());

        assertEquals(new Amount(3, 26), report.committed());
        assertEquals(new Amount(2, 20), report.completed());
        assertEquals(new Amount(1, 6), report.carriedOver());
        assertEquals(77, report.completionPercent().points());
        assertEquals(67, report.completionPercent().tasks());
        assertFalse(report.live());
        assertNull(report.notDone());
        assertEquals(LocalDate.of(2026, 12, 6), report.sprint().endedOn());
    }

    @Test
    void anEndedSprintKeepsItsFrozenEstimates() {
        // AC 20: task 1 was re-estimated from 13 to 40 after the close.
        task(1, 40);
        task(2, 7);
        task(3, 6);
        SprintReportResponse report = closedWith26Committed(List.of());

        assertEquals(new Amount(2, 20), report.completed());
        assertEquals(13, report.tasks().completed().get(0).points());
    }

    @Test
    void removedTasksUseTheCommittedEstimateElseTheCurrentOne() {
        task(4, 8);
        task(5, 3);
        SprintReportResponse report = SprintReportCalculator.build(sprint,
                List.of(committed(4, 5)),
                List.of(change(4, REMOVED), change(5, ADDED), change(5, REMOVED)),
                List.of(), List.of(), tasks, TODAY);

        assertEquals(new Amount(2, 8), report.removed());
        assertEquals(List.of(5L), report.tasks().addedAfterStart().stream().map(i -> i.taskId()).toList());
    }

    @Test
    void aTaskTakenOutAndPutBackIsNotRemoved() {
        task(1, 13);
        task(2, 7);
        task(3, 6);
        SprintReportResponse report = closedWith26Committed(List.of(change(3, REMOVED), change(3, ADDED)));

        assertEquals(new Amount(0, 0), report.removed());
        assertEquals(new Amount(0, 0), report.added(), "a committed task put back is not added work");
    }

    @Test
    void anActiveSprintIsLive() {
        sprint.setStatus(SprintStatus.ACTIVE);
        sprint.setCompletedAt(null);
        task(1, 5);
        task(2, 3);
        SprintReportResponse report = SprintReportCalculator.build(sprint,
                List.of(committed(1, 2), committed(2, 3)), List.of(), List.of(),
                List.of(new SprintTaskRow(1L, 5, BoardColumnCategory.DONE),
                        new SprintTaskRow(2L, 3, BoardColumnCategory.IN_PROGRESS)), tasks, TODAY);

        assertTrue(report.live());
        assertEquals(new Amount(2, 5), report.committed(), "committed stays the start snapshot");
        assertEquals(new Amount(1, 5), report.completed(), "the sprint's own tasks are live");
        assertEquals(new Amount(1, 3), report.notDone());
        assertNull(report.carriedOver());
        assertNull(report.tasks().carriedOver());
    }
}
