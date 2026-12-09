package team.sprintory_backend.health.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.services.WorkloadService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.health.dto.ProjectHealthResponse;
import team.sprintory_backend.health.dto.ProjectHealthResponse.ActiveSprint;
import team.sprintory_backend.health.dto.ProjectHealthResponse.MilestoneRef;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Signals;
import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.repositories.ProgressReportRepository;
import team.sprintory_backend.schedule.services.ScheduleService;
import team.sprintory_backend.sprint.models.BurndownDays;
import team.sprintory_backend.sprint.models.BurndownUnit;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.BurndownCalculator;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The project health card (PMP-57, docs/project-health-docs.md). Read-only: every signal comes
 * from the code of the page it links to, so the numbers match there.
 */
@Service
@RequiredArgsConstructor
public class ProjectHealthService {

    private static final int MAX_IDS = 100;

    private final ProjectAccess access;
    private final WorkspaceAccess workspaceAccess;
    private final ProjectMemberRepository members;
    private final ProgressReportRepository progress;
    private final ScheduleService scheduleService;
    private final MilestoneService milestoneService;
    private final SprintRepository sprints;
    private final TaskRepository tasks;
    private final WorkloadService workloadService;

    /** One snapshot for the access check and every signal, like the reports. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProjectHealthResponse health(User actor, Long projectId) {
        ProjectAccessResult checked = access.requireVisible(projectId, actor);
        // A workspace admin outside the project cannot see its work (§1).
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        return compute(checked, actor);
    }

    /**
     * The labels of the workspace project cards (§4): the same calculation as {@link #health} per
     * project, in the order of {@code ids}. Projects the caller is not a member of are left out.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<ProjectHealthResponse> batch(User actor, Long workspaceId, List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > MAX_IDS) {
            throw new BadRequestException("Provide between 1 and 100 project ids.");
        }
        WorkspaceMember workspaceMember = workspaceAccess.requireMember(workspaceId, actor);
        Map<Long, ProjectMember> mine = members.findWithRolesByProjectIdsAndUserId(ids, actor.getId()).stream()
                .filter(member -> member.getProject().getWorkspace().getId().equals(workspaceId))
                .collect(Collectors.toMap(member -> member.getProject().getId(), Function.identity()));
        List<ProjectHealthResponse> result = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            ProjectMember member = mine.get(id);
            if (member == null) continue;
            // Health reads only the caller's project roles, never workspace admin rights.
            result.add(compute(new ProjectAccessResult(member.getProject(), workspaceMember, member,
                    ProjectRole.permissionsOf(member.getRoles())), actor));
        }
        return result;
    }

    private ProjectHealthResponse compute(ProjectAccessResult checked, User actor) {
        Project project = checked.project();
        LocalDate today = LocalDate.now();
        if (project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            return response(project, today, null);
        }
        Long projectId = project.getId();

        List<MilestoneRef> overdueMilestones = milestoneService.list(actor, projectId).milestones().stream()
                .filter(m -> m.status() == MilestoneStatus.OVERDUE)
                .map(m -> new MilestoneRef(m.id(), m.name(), m.targetDate()))
                .toList();

        // The Burndown page's defaults (points, working days, UTC today), so "Behind" is the label shown there.
        Sprint sprint = sprints.findFirstByProjectIdAndStatus(projectId, SprintStatus.ACTIVE).orElse(null);
        ActiveSprint activeSprint = null;
        if (sprint != null) {
            Long committed = sprint.getCommittedPoints() == null ? null : sprint.getCommittedPoints().longValue();
            activeSprint = new ActiveSprint(sprint.getId(), sprint.getName(), BurndownCalculator.status(sprint,
                    committed, tasks.sprintTotals(sprint.getId(), BoardColumnCategory.DONE),
                    LocalDate.now(ZoneOffset.UTC), BurndownUnit.POINTS, BurndownDays.WORKING));
        }

        // Only PM, PO and SM see it; for everyone else it stays null and never reaches the label.
        Integer overallocated = WorkloadService.scope(checked) == AllocationScope.ALL
                ? workloadService.card(checked, actor, today).overallocatedCount()
                : null;

        Signals signals = new Signals(
                progress.overdueCount(projectId, null, null, today, BoardColumnCategory.DONE),
                scheduleService.conflicts(projectId, null, null).size(),
                overallocated, overdueMilestones, activeSprint);
        return response(project, today, signals);
    }

    private static ProjectHealthResponse response(Project project, LocalDate today, Signals signals) {
        ProjectHealth health = ProjectHealth.of(project.getLifecycleStatus(), signals);
        return new ProjectHealthResponse(project.getId(), project.getLifecycleStatus(), today,
                health.label(), health.reasons(), signals);
    }
}
