package team.sprintory_backend.report.dto;

import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

/**
 * Progress report (PMP-55): the selected tasks of one type, priority, assignee and column
 * category. {@code points} counts unestimated tasks as 0; {@code assigneeId} null = unassigned.
 */
public record ProgressGroupRow(TaskType type, TaskPriority priority, Long assigneeId, String assigneeName,
                               BoardColumnCategory category, long tasks, long points, long unestimated) {
}
