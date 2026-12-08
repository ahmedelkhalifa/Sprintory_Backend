package team.sprintory_backend.report.dto;

import team.sprintory_backend.milestone.dto.MilestoneProgress;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

/**
 * The Progress report (PMP-55, docs/reports-docs.md §4). The same object feeds the screen and the
 * PMP-56 exports. {@code from} and {@code to} are the trend's range; the filters narrow everything
 * except {@code milestones}, which only {@code milestoneId} narrows.
 */
public record ProgressReportResponse(LocalDate today, LocalDate from, LocalDate to, Long sprintId, Long milestoneId,
                                     Summary summary, List<TypeRow> byType, List<PriorityRow> byPriority,
                                     List<AssigneeRow> byAssignee, List<MilestoneRow> milestones, Risks risks,
                                     List<TrendWeek> trend) {

    /** {@code percentComplete} is measured in {@code percentBasis}; null when there are no tasks. */
    public record Summary(long totalTasks, long doneTasks, long inProgressTasks, long todoTasks,
                          long totalPoints, long donePoints, long inProgressPoints, long todoPoints,
                          long unestimatedTasks, MilestoneProgress.Basis percentBasis, Integer percentComplete) {
    }

    public record TypeRow(TaskType type, long totalTasks, long doneTasks, long totalPoints, long donePoints) {
    }

    public record PriorityRow(TaskPriority priority, long totalTasks, long doneTasks, long totalPoints,
                              long donePoints) {
    }

    /** {@code userId} null is the "Unassigned" row. */
    public record AssigneeRow(Long userId, String name, long totalTasks, long doneTasks, long totalPoints,
                              long donePoints) {
    }

    /** As on the Milestones page, so both pages show the same numbers. */
    public record MilestoneRow(Long id, String name, LocalDate targetDate, MilestoneStatus status,
                               MilestoneProgress progress) {
    }

    public record Risks(long overdueTasks, long blockedTasks, long scheduleConflicts) {
    }

    /** One week of the trend, clipped to the range; {@code start} and {@code end} are inclusive. */
    public record TrendWeek(LocalDate start, LocalDate end, long created, long completed) {
    }
}
