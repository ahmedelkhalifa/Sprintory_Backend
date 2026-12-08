package team.sprintory_backend.task.api;

import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * PMP-105: validated, immutable filter values for a project's task list.
 *
 * <p>Designed for use with Spring MVC query parameters on
 * {@code GET /api/v1/projects/{projectId}/tasks}. This deliberately does not
 * depend on PMP-104's Task entity, TaskService, or enum implementations.
 * The application service must still enforce project membership, exclude
 * soft-deleted tasks, and combine the filters in a database query.
 */
public record TaskSearchFilters(
        String q,
        String type,
        String priority,
        Long statusId,
        Long assigneeId,
        String label,
        Long sprintId,
        Boolean noSprint,
        Boolean blockedOnly,
        Long milestoneId,
        Boolean noMilestone,
        List<Long> assigneeIds,
        Boolean includeSubtaskAssignees,
        Boolean overdueOnly
) {
    private static final Set<String> TYPES = Set.of("STORY", "TASK", "BUG");
    private static final Set<String> PRIORITIES = Set.of("HIGHEST", "HIGH", "MEDIUM", "LOW", "LOWEST");

    public TaskSearchFilters {
        q = optionalText(q);
        type = optionalChoice(type, TYPES, "type");
        priority = optionalChoice(priority, PRIORITIES, "priority");
        statusId = optionalPositiveId(statusId, "statusId");
        assigneeId = optionalPositiveId(assigneeId, "assigneeId");
        assigneeIds = assigneeIds == null ? List.of() : assigneeIds.stream().map(id -> {
            if (id == null) throw new BadRequestException("'assigneeIds' must contain positive IDs.");
            return optionalPositiveId(id, "assigneeIds");
        }).distinct().sorted().toList();
        if (assigneeId != null && !assigneeIds.isEmpty()) {
            throw new BadRequestException("Choose assigneeId or assigneeIds, not both.");
        }
        includeSubtaskAssignees = Boolean.TRUE.equals(includeSubtaskAssignees)
                && (assigneeId != null || !assigneeIds.isEmpty()) ? true : null;
        label = optionalText(label);
        sprintId = optionalPositiveId(sprintId, "sprintId");
        noSprint = Boolean.TRUE.equals(noSprint) ? true : null;
        blockedOnly = Boolean.TRUE.equals(blockedOnly) ? true : null;
        if (sprintId != null && noSprint != null) {
            throw new BadRequestException("Choose sprintId or noSprint, not both.");
        }
        milestoneId = optionalPositiveId(milestoneId, "milestoneId");
        noMilestone = Boolean.TRUE.equals(noMilestone) ? true : null;
        if (milestoneId != null && noMilestone != null) {
            throw new BadRequestException("Choose milestoneId or noMilestone, not both.");
        }
        overdueOnly = Boolean.TRUE.equals(overdueOnly) ? true : null;
    }

    /** Callers without the overdue filter (PMP-55). */
    public TaskSearchFilters(String q, String type, String priority, Long statusId, Long assigneeId,
                             String label, Long sprintId, Boolean noSprint, Boolean blockedOnly,
                             Long milestoneId, Boolean noMilestone, List<Long> assigneeIds,
                             Boolean includeSubtaskAssignees) {
        this(q, type, priority, statusId, assigneeId, label, sprintId, noSprint, blockedOnly,
                milestoneId, noMilestone, assigneeIds, includeSubtaskAssignees, null);
    }

    /** Existing callers retain the single-assignee contract. */
    public TaskSearchFilters(String q, String type, String priority, Long statusId, Long assigneeId,
                             String label, Long sprintId, Boolean noSprint, Boolean blockedOnly,
                             Long milestoneId, Boolean noMilestone) {
        this(q, type, priority, statusId, assigneeId, label, sprintId, noSprint, blockedOnly,
                milestoneId, noMilestone, null, null);
    }

    public List<Long> effectiveAssigneeIds() {
        return assigneeId == null ? assigneeIds : List.of(assigneeId);
    }

    /** Backwards-compatible constructor for callers without sprint filtering. */
    public TaskSearchFilters(String q, String type, String priority, Long statusId,
                             Long assigneeId, String label) {
        this(q, type, priority, statusId, assigneeId, label, null, null, null, null, null);
    }

    /** Backwards-compatible constructor for callers without milestone filtering. */
    public TaskSearchFilters(String q, String type, String priority, Long statusId, Long assigneeId,
                             String label, Long sprintId, Boolean noSprint, Boolean blockedOnly) {
        this(q, type, priority, statusId, assigneeId, label, sprintId, noSprint, blockedOnly, null, null);
    }

    /**
     * Existing callers can pass the original six optional {@code @RequestParam} values
     * directly to this factory. Null/blank values mean "no filter".
     */
    public static TaskSearchFilters fromQuery(String q, String type, String priority,
                                              Long statusId, Long assigneeId, String label) {
        return new TaskSearchFilters(q, type, priority, statusId, assigneeId, label, null, null, null);
    }

    public static TaskSearchFilters fromQuery(String q, String type, String priority,
                                              Long statusId, Long assigneeId, String label,
                                              Long sprintId, Boolean noSprint) {
        return new TaskSearchFilters(q, type, priority, statusId, assigneeId, label, sprintId, noSprint, null);
    }

    public TaskSearchFilters(String q, String type, String priority, Long statusId, Long assigneeId,
                             String label, Long sprintId, Boolean noSprint) {
        this(q,type,priority,statusId,assigneeId,label,sprintId,noSprint,null);
    }

    public boolean isUnfiltered() {
        return q == null && type == null && priority == null
                && statusId == null && effectiveAssigneeIds().isEmpty() && label == null
                && sprintId == null && noSprint == null && blockedOnly == null
                && milestoneId == null && noMilestone == null && overdueOnly == null;
    }

    private static String optionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String optionalChoice(String value, Set<String> allowed, String field) {
        String cleaned = optionalText(value);
        if (cleaned == null) {
            return null;
        }
        String normalized = cleaned.toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw new BadRequestException("Invalid '" + field + "' filter.");
        }
        return normalized;
    }

    private static Long optionalPositiveId(Long value, String field) {
        if (value != null && value <= 0) {
            throw new BadRequestException("'" + field + "' must be a positive ID.");
        }
        return value;
    }
}
