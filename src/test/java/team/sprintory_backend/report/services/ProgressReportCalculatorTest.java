package team.sprintory_backend.report.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.milestone.dto.MilestoneProgress;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.report.dto.DayCount;
import team.sprintory_backend.report.dto.ProgressGroupRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.AssigneeRow;
import team.sprintory_backend.report.dto.ProgressReportResponse.Summary;
import team.sprintory_backend.report.dto.ProgressReportResponse.TrendWeek;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static team.sprintory_backend.project.models.BoardColumnCategory.DONE;
import static team.sprintory_backend.project.models.BoardColumnCategory.IN_PROGRESS;
import static team.sprintory_backend.project.models.BoardColumnCategory.TODO;

/** docs/reports-docs.md §3–§4. */
class ProgressReportCalculatorTest {

    private static ProgressGroupRow row(Long assigneeId, String name, BoardColumnCategory category,
                                        long tasks, long points, long unestimated) {
        return new ProgressGroupRow(TaskType.TASK, TaskPriority.MEDIUM, assigneeId, name, category, tasks, points,
                unestimated);
    }

    @Test
    void percentIsByPointsWhenAnyTaskHasPoints() {
        // AC 7: 20 tasks and 50 points, 8 tasks and 20 points done.
        Summary summary = ProgressReportCalculator.summary(List.of(
                row(1L, "Amir", DONE, 8, 20, 0), row(1L, "Amir", IN_PROGRESS, 4, 12, 0), row(1L, "Amir", TODO, 8, 18, 0)));

        assertEquals(20, summary.totalTasks());
        assertEquals(50, summary.totalPoints());
        assertEquals(MilestoneProgress.Basis.POINTS, summary.percentBasis());
        assertEquals(40, summary.percentComplete());
    }

    @Test
    void percentIsByTaskCountWithoutEstimates() {
        // AC 8: nothing estimated, 1 of 3 tasks done.
        Summary summary = ProgressReportCalculator.summary(List.of(
                row(1L, "Amir", DONE, 1, 0, 1), row(1L, "Amir", TODO, 2, 0, 2)));

        assertEquals(MilestoneProgress.Basis.TASKS, summary.percentBasis());
        assertEquals(33, summary.percentComplete());
        assertEquals(3, summary.unestimatedTasks());
    }

    @Test
    void percentRoundsHalfUpAndIsNullForNothing() {
        assertEquals(77, ProgressReportCalculator.percent(20, 26));
        assertEquals(13, ProgressReportCalculator.percent(1, 8));
        assertEquals(null, ProgressReportCalculator.percent(0, 0));
    }

    @Test
    void assigneesAreByNameWithUnassignedLast() {
        List<AssigneeRow> rows = ProgressReportCalculator.byAssignee(List.of(
                row(null, null, TODO, 2, 3, 0), row(2L, "zed Last", DONE, 1, 5, 0), row(3L, "Amy First", TODO, 1, 1, 0),
                row(2L, "zed Last", TODO, 1, 2, 0)));

        assertEquals(List.of("Amy First", "zed Last", "Unassigned"), rows.stream().map(AssigneeRow::name).toList());
        assertEquals(new AssigneeRow(2L, "zed Last", 2, 1, 7, 5), rows.get(1));
        assertEquals(null, rows.get(2).userId());
    }

    @Test
    void trendWeeksRunMondayToSundayClippedToTheRange() {
        LocalDate wednesday = LocalDate.of(2026, 12, 2);
        LocalDate tuesday = LocalDate.of(2026, 12, 15);
        List<TrendWeek> weeks = ProgressReportCalculator.trend(
                List.of(new DayCount(LocalDate.of(2026, 12, 6), 2), new DayCount(LocalDate.of(2026, 12, 15), 1)),
                List.of(new DayCount(LocalDate.of(2026, 12, 7), 3)), wednesday, tuesday);

        assertEquals(List.of(
                new TrendWeek(wednesday, LocalDate.of(2026, 12, 6), 2, 0),
                new TrendWeek(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), 0, 3),
                new TrendWeek(LocalDate.of(2026, 12, 14), tuesday, 1, 0)), weeks);
    }
}
