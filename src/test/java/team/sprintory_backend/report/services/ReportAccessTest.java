package team.sprintory_backend.report.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Person;
import team.sprintory_backend.report.repositories.ProgressReportRepository;
import team.sprintory_backend.report.repositories.SprintReportRepository;
import team.sprintory_backend.schedule.services.ScheduleService;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.repositories.SprintCommitmentRepository;
import team.sprintory_backend.sprint.repositories.SprintOutcomeRepository;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.repositories.SprintScopeChangeRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Who may read the reports (docs/reports-docs.md §2, §7). The numbers are tested on the calculators. */
class ReportAccessTest {
    private ProjectAccess access;
    private SprintRepository sprints;
    private ProjectMemberRepository members;
    private AllocationRepository allocations;
    private UserRepository users;
    private ProgressReportService progress;
    private SprintReportService sprintReports;
    private WorkloadHistoryService workloadHistory;

    private Workspace workspace;
    private Project project;
    private User pm, dev, viewer, admin, former;

    @BeforeEach
    void setUp() {
        access = mock(ProjectAccess.class);
        sprints = mock(SprintRepository.class);
        members = mock(ProjectMemberRepository.class);
        allocations = mock(AllocationRepository.class);
        users = mock(UserRepository.class);
        progress = new ProgressReportService(access, mock(ProgressReportRepository.class), sprints,
                mock(MilestoneService.class), mock(ScheduleService.class));
        sprintReports = new SprintReportService(access, sprints, mock(SprintCommitmentRepository.class),
                mock(SprintScopeChangeRepository.class), mock(SprintOutcomeRepository.class),
                mock(SprintReportRepository.class));
        workloadHistory = new WorkloadHistoryService(access, members, allocations, users);

        workspace = Workspace.builder().id(1L).name("Acme").slug("acme").build();
        project = Project.builder().id(10L).workspace(workspace).name("Mobile").key("MOB")
                .template(ProjectTemplate.SCRUM).build();
        pm = user(1L, "Pat", "Manager");
        dev = user(2L, "Damir", "Developer");
        viewer = user(3L, "Vera", "Viewer");
        admin = user(4L, "Ada", "Admin");
        former = user(5L, "Fred", "Former");
    }

    private static User user(long id, String first, String last) {
        return User.builder().id(id).firstName(first).lastName(last).email(first.toLowerCase() + "@test.invalid").build();
    }

    private ProjectMember member(User user, ProjectRole role) {
        return ProjectMember.builder().project(project).user(user).roles(new HashSet<>(Set.of(role))).build();
    }

    private void as(User caller, ProjectRole role) {
        when(access.requireVisible(10L, caller)).thenReturn(new ProjectAccessResult(project,
                WorkspaceMember.builder().workspace(workspace).user(caller).build(), member(caller, role),
                ProjectRole.permissionsOf(List.of(role))));
    }

    /** A workspace admin who is not in the project. */
    private void asOutsideAdmin() {
        when(access.requireVisible(10L, admin)).thenReturn(new ProjectAccessResult(project,
                WorkspaceMember.builder().workspace(workspace).user(admin).build(), null,
                ProjectPermission.WORKSPACE_ADMIN));
    }

    private Sprint sprint() {
        Sprint sprint = new Sprint(project, 1, "MOB Sprint 1", "Goal", null, null, null);
        sprint.setId(20L);
        when(sprints.findById(20L)).thenReturn(Optional.of(sprint));
        return sprint;
    }

    @Test
    void aWorkspaceAdminOutsideTheProjectGets404OnEveryReport() {
        asOutsideAdmin();
        sprint();

        assertThrows(ResourceNotFoundException.class, () -> progress.progress(admin, 10L, null, null, null, null));
        assertThrows(ResourceNotFoundException.class, () -> sprintReports.report(admin, 20L));
        assertThrows(ResourceNotFoundException.class, () -> workloadHistory.history(admin, 10L, null, null));
    }

    @Test
    void aSprintFilterOfAnotherProjectIsNotFound() {
        as(dev, ProjectRole.MEMBER);
        when(sprints.findProjectId(99L)).thenReturn(Optional.of(11L));

        assertEquals("Sprint not found.", assertThrows(ResourceNotFoundException.class,
                () -> progress.progress(dev, 10L, null, null, 99L, null)).getMessage());
    }

    @Test
    void aPlannedSprintHasNoReport() {
        as(dev, ProjectRole.MEMBER);
        sprint();

        assertEquals("Sprint has not started.", assertThrows(SprintConflictException.class,
                () -> sprintReports.report(dev, 20L)).getMessage());
    }

    @Test
    void aViewerGets403OnWorkloadHistory() {
        as(viewer, ProjectRole.VIEWER);

        assertThrows(AccessDeniedException.class, () -> workloadHistory.history(viewer, 10L, null, null));
    }

    @Test
    void aDeveloperSeesOnlyTheirOwnRowAndNoTeamLine() {
        as(dev, ProjectRole.MEMBER);

        WorkloadHistoryResponse response = workloadHistory.history(dev, 10L, null, null);

        assertEquals(AllocationScope.OWN, response.scope());
        assertEquals(List.of(2L), response.people().stream().map(Person::userId).toList());
        assertNull(response.overallocatedPeople());
    }

    @Test
    void aManagerAlsoSeesFormerMembersWhoWereAllocated() {
        // AC 29: Fred left the project; current Viewers never appear.
        as(pm, ProjectRole.PROJECT_MANAGER);
        when(members.findAllWithUserAndRolesByProjectId(10L)).thenReturn(List.of(
                member(pm, ProjectRole.PROJECT_MANAGER), member(dev, ProjectRole.MEMBER), member(viewer, ProjectRole.VIEWER)));
        when(allocations.findAllocatedUserIds(eq(10L), any(), any())).thenReturn(List.of(2L, 5L));
        when(users.findAllById(List.of(5L))).thenReturn(List.of(former));

        WorkloadHistoryResponse response = workloadHistory.history(pm, 10L, null, null);

        assertEquals(AllocationScope.ALL, response.scope());
        assertEquals(Set.of(1L, 2L, 5L), Set.copyOf(response.people().stream().map(Person::userId).toList()));
        assertFalse(response.people().stream().filter(p -> p.userId().equals(5L)).findFirst().orElseThrow()
                .currentMember());
        assertEquals(0, response.overallocatedPeople());
    }
}
