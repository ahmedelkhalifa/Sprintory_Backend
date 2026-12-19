package team.sprintory_backend.task.dto;

import team.sprintory_backend.dependency.dto.DependencyTaskSummary;
import team.sprintory_backend.ai.models.InsightSeverity;
import team.sprintory_backend.github.dto.PullRequestSummary;
import team.sprintory_backend.milestone.dto.MilestoneSummary;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Public task representation, never exposing the soft-delete marker or database entities. */
public record TaskResponse(
        Long id,
        Long projectId,
        String key,
        String title,
        TaskType type,
        TaskPriority priority,
        Long statusId,
        String statusName,
        Long assigneeId,
        Integer estimate,
        List<String> labels,
        String description,
        Long sprintId,
        Instant createdAt,
        Instant updatedAt,
        WipWarning wipWarning,
        Long parentTaskId,
        Integer estimateMinutes,
        int subtaskTotal,
        int subtaskDone,
        /** "Carried over ×N" (PMP-41): ended sprints this task left unfinished; 0 for subtasks. */
        int carriedOverCount,
        boolean blocked,
        List<DependencyTaskSummary> openBlockers,
        LocalDate startDate,
        LocalDate dueDate,
        /** R12: the task's milestone, or for a subtask its parent's; null when there is none. */
        MilestoneSummary milestone,
        /** R28: the most recently changed linked pull request (the board badge); null when none. */
        PullRequestSummary pullRequest,
        boolean closedAsWontDo,
        List<Long> assigneeIds,
        InsightSeverity riskLevel
) {
    public TaskResponse(Long id, Long projectId, String key, String title, TaskType type,
                        TaskPriority priority, Long statusId, String statusName, Long assigneeId,
                        Integer estimate, List<String> labels, String description, Long sprintId,
                        Instant createdAt, Instant updatedAt) {
        this(id, projectId, key, title, type, priority, statusId, statusName, assigneeId,
                estimate, labels, description, sprintId, createdAt, updatedAt, null, null, null, 0, 0, 0, false, List.of(), null, null, null, null, false, legacyIds(assigneeId), null);
    }

    private static List<Long> legacyIds(Long assigneeId) {
        return assigneeId == null ? List.of() : List.of(assigneeId);
    }

    /** Preserve the PMP-125 16-argument constructor for existing callers. */
    public TaskResponse(Long id, Long projectId, String key, String title, TaskType type,
                        TaskPriority priority, Long statusId, String statusName, Long assigneeId,
                        Integer estimate, List<String> labels, String description, Long sprintId,
                        Instant createdAt, Instant updatedAt, WipWarning wipWarning) {
        this(id, projectId, key, title, type, priority, statusId, statusName, assigneeId,
                estimate, labels, description, sprintId, createdAt, updatedAt, wipWarning,
                null, null, 0, 0, 0, false, List.of(), null, null, null, null, false, legacyIds(assigneeId), null);
    }

    public TaskResponse withProgress(int total, int done) {
        return new TaskResponse(id, projectId, key, title, type, priority, statusId, statusName,
                assigneeId, estimate, labels, description, sprintId, createdAt, updatedAt,
                wipWarning, parentTaskId, estimateMinutes, total, done, carriedOverCount, blocked, openBlockers, startDate, dueDate,
                milestone, pullRequest, closedAsWontDo, assigneeIds, riskLevel);
    }

    public TaskResponse withWipWarning(WipWarning warning) {
        return new TaskResponse(id, projectId, key, title, type, priority, statusId, statusName,
                assigneeId, estimate, labels, description, sprintId, createdAt, updatedAt, warning,
                parentTaskId, estimateMinutes, subtaskTotal, subtaskDone, carriedOverCount, blocked, openBlockers, startDate, dueDate,
                milestone, pullRequest, closedAsWontDo, assigneeIds, riskLevel);
    }

    public TaskResponse withBlockers(List<DependencyTaskSummary> blockers) {
        return new TaskResponse(id, projectId, key, title, type, priority, statusId, statusName,
            assigneeId, estimate, labels, description, sprintId, createdAt, updatedAt,
            wipWarning, parentTaskId, estimateMinutes, subtaskTotal, subtaskDone, carriedOverCount,
            !blockers.isEmpty(), List.copyOf(blockers), startDate, dueDate, milestone, pullRequest, closedAsWontDo, assigneeIds, riskLevel);
    }

    public TaskResponse withPullRequest(PullRequestSummary pr) {
        return new TaskResponse(id, projectId, key, title, type, priority, statusId, statusName,
            assigneeId, estimate, labels, description, sprintId, createdAt, updatedAt,
            wipWarning, parentTaskId, estimateMinutes, subtaskTotal, subtaskDone, carriedOverCount,
            blocked, openBlockers, startDate, dueDate, milestone, pr, closedAsWontDo, assigneeIds, riskLevel);
    }

    public TaskResponse withRiskLevel(InsightSeverity level) {
        return new TaskResponse(id, projectId, key, title, type, priority, statusId, statusName,
                assigneeId, estimate, labels, description, sprintId, createdAt, updatedAt,
                wipWarning, parentTaskId, estimateMinutes, subtaskTotal, subtaskDone, carriedOverCount,
                blocked, openBlockers, startDate, dueDate, milestone, pullRequest, closedAsWontDo, assigneeIds, level);
    }

    /** Labels sorted for stable order; sprintId reflects the parent sprint for subtasks. */
    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getProject().getId(), task.getKey(), task.getTitle(),
                task.getType(), task.getPriority(), task.getStatus().getId(), task.getStatus().getName(),
                task.getAssignee() == null ? null : task.getAssignee().getId(),
                task.getParent() == null ? task.getEstimate() : null,
                task.getLabels().stream().sorted().toList(), task.getDescription(),
                (task.getParent() == null
                        ? (task.getSprint() == null ? null : task.getSprint().getId())
                        : (task.getParent().getSprint() == null ? null : task.getParent().getSprint().getId())),
                toInstant(task.getCreatedAt()), toInstant(task.getUpdatedAt()), null,
                task.getParent() == null ? null : task.getParent().getId(), task.getEstimateMinutes(), 0, 0,
                task.getParent() == null ? task.getCarryOverCount() : 0, false, List.of(), task.getStartDate(), task.getDueDate(),
                MilestoneSummary.of(task.getParent() == null ? task.getMilestone() : task.getParent().getMilestone()),
                null, task.isClosedAsWontDo(), task.orderedAssignees().stream().map(team.sprintory_backend.user.models.User::getId).toList(), null);
    }

    /** The audit columns are local date-times written in the server's zone. */
    private static Instant toInstant(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
    }
}