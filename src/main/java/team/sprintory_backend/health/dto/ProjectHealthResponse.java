package team.sprintory_backend.health.dto;

import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.sprint.models.BurndownStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * The project health card (PMP-57, docs/project-health-docs.md §3). The batch endpoint for the
 * workspace project cards returns a list of the same object. {@code signals} is null for a
 * COMPLETED or ARCHIVED project.
 */
public record ProjectHealthResponse(Long projectId, ProjectLifecycleState lifecycleStatus, LocalDate today,
                                    Label label, List<Reason> reasons, Signals signals) {

    public enum Label { HEALTHY, NEEDS_ATTENTION, AT_RISK, COMPLETED, ARCHIVED }

    /** Declared most serious first: {@code reasons} follows this order. */
    public enum Reason { OVERDUE_MILESTONES, SPRINT_BEHIND, OVERDUE_TASKS, SCHEDULE_CONFLICTS, OVERALLOCATED_PEOPLE }

    /** {@code overallocatedPeople} null means hidden from this caller (not PM, PO or SM). */
    public record Signals(long overdueTasks, int scheduleConflicts, Integer overallocatedPeople,
                          List<MilestoneRef> overdueMilestones, ActiveSprint activeSprint) {
    }

    public record MilestoneRef(Long id, String name, LocalDate targetDate) {
    }

    /** {@code burndownStatus} null when the sprint has no committed amount (e.g. imported from Jira). */
    public record ActiveSprint(Long id, String name, BurndownStatus burndownStatus) {
    }
}
