package team.sprintory_backend.health.services;

import org.junit.jupiter.api.Test;
import team.sprintory_backend.health.dto.ProjectHealthResponse.ActiveSprint;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Label;
import team.sprintory_backend.health.dto.ProjectHealthResponse.MilestoneRef;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Reason;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Signals;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.sprint.models.BurndownStatus;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE;

/** docs/project-health-docs.md §3.4, one test per rule. */
class ProjectHealthTest {

    private static final List<MilestoneRef> NO_MILESTONES = List.of();
    private static final List<MilestoneRef> ONE_OVERDUE = List.of(new MilestoneRef(5L, "Beta", LocalDate.of(2026, 12, 1)));

    private static ActiveSprint sprint(BurndownStatus status) {
        return new ActiveSprint(42L, "Sprint 3", status);
    }

    @Test void anOverdueMilestoneIsAtRiskAndEveryPresentSignalIsAReasonMostSeriousFirst() {
        ProjectHealth health = ProjectHealth.of(ACTIVE,
                new Signals(3, 2, 1, ONE_OVERDUE, sprint(BurndownStatus.BEHIND)));

        assertEquals(Label.AT_RISK, health.label());
        assertEquals(List.of(Reason.OVERDUE_MILESTONES, Reason.SPRINT_BEHIND, Reason.OVERDUE_TASKS,
                Reason.SCHEDULE_CONFLICTS, Reason.OVERALLOCATED_PEOPLE), health.reasons());
    }

    @Test void aBehindSprintIsAtRiskButOnTrackIsNoReason() {
        assertEquals(Label.AT_RISK,
                ProjectHealth.of(ACTIVE, new Signals(0, 0, 0, NO_MILESTONES, sprint(BurndownStatus.BEHIND))).label());
        assertEquals(new ProjectHealth(Label.HEALTHY, List.of()),
                ProjectHealth.of(ACTIVE, new Signals(0, 0, 0, NO_MILESTONES, sprint(BurndownStatus.ON_TRACK))));
    }

    @Test void overdueTasksConflictsOrOverallocatedPeopleNeedAttention() {
        assertEquals(new ProjectHealth(Label.NEEDS_ATTENTION, List.of(Reason.OVERDUE_TASKS)),
                ProjectHealth.of(ACTIVE, new Signals(3, 0, 0, NO_MILESTONES, null)));
        assertEquals(new ProjectHealth(Label.NEEDS_ATTENTION, List.of(Reason.SCHEDULE_CONFLICTS)),
                ProjectHealth.of(ACTIVE, new Signals(0, 2, 0, NO_MILESTONES, null)));
        assertEquals(new ProjectHealth(Label.NEEDS_ATTENTION, List.of(Reason.OVERALLOCATED_PEOPLE)),
                ProjectHealth.of(ACTIVE, new Signals(0, 0, 2, NO_MILESTONES, null)));
    }

    @Test void noSignalsIsHealthyAndHiddenOverallocationNeverCounts() {
        assertEquals(new ProjectHealth(Label.HEALTHY, List.of()),
                ProjectHealth.of(ACTIVE, new Signals(0, 0, null, NO_MILESTONES, null)));
    }

    @Test void completedAndArchivedProjectsShowTheirStateWithoutReasons() {
        assertEquals(new ProjectHealth(Label.COMPLETED, List.of()), ProjectHealth.of(ProjectLifecycleState.COMPLETED, null));
        assertEquals(new ProjectHealth(Label.ARCHIVED, List.of()), ProjectHealth.of(ProjectLifecycleState.ARCHIVED, null));
    }
}
