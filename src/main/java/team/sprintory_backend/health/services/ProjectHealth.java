package team.sprintory_backend.health.services;

import team.sprintory_backend.health.dto.ProjectHealthResponse.Label;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Reason;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Signals;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.sprint.models.BurndownStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * PMP-57: the health label and its reasons (docs/project-health-docs.md §3.4). Pure: the signals
 * are read by {@link ProjectHealthService}.
 */
public record ProjectHealth(Label label, List<Reason> reasons) {

    /** @param signals null for a COMPLETED or ARCHIVED project */
    public static ProjectHealth of(ProjectLifecycleState lifecycle, Signals signals) {
        if (lifecycle == ProjectLifecycleState.COMPLETED) return new ProjectHealth(Label.COMPLETED, List.of());
        if (lifecycle == ProjectLifecycleState.ARCHIVED) return new ProjectHealth(Label.ARCHIVED, List.of());

        List<Reason> reasons = new ArrayList<>();
        if (!signals.overdueMilestones().isEmpty()) reasons.add(Reason.OVERDUE_MILESTONES);
        if (signals.activeSprint() != null && signals.activeSprint().burndownStatus() == BurndownStatus.BEHIND) {
            reasons.add(Reason.SPRINT_BEHIND);
        }
        if (signals.overdueTasks() > 0) reasons.add(Reason.OVERDUE_TASKS);
        if (signals.scheduleConflicts() > 0) reasons.add(Reason.SCHEDULE_CONFLICTS);
        // Null is hidden from the caller, so it never counts: the label must not reveal it.
        if (signals.overallocatedPeople() != null && signals.overallocatedPeople() > 0) {
            reasons.add(Reason.OVERALLOCATED_PEOPLE);
        }

        Label label = reasons.contains(Reason.OVERDUE_MILESTONES) || reasons.contains(Reason.SPRINT_BEHIND)
                ? Label.AT_RISK
                : reasons.isEmpty() ? Label.HEALTHY : Label.NEEDS_ATTENTION;
        return new ProjectHealth(label, List.copyOf(reasons));
    }
}
