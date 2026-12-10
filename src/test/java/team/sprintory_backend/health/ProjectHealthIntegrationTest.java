package team.sprintory_backend.health;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.health.dto.ProjectHealthResponse;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Label;
import team.sprintory_backend.health.dto.ProjectHealthResponse.Reason;
import team.sprintory_backend.health.services.ProjectHealthService;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PMP-57 on real PostgreSQL: the signals come from their pages' queries. Each method rolls back. */
@Transactional
class ProjectHealthIntegrationTest extends AbstractIntegrationTest {
    @Autowired private EntityManager em;
    @Autowired private ProjectHealthService health;
    @Autowired private ProjectService projects;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private ProjectMemberRepository members;
    @Autowired private TaskApiService tasks;
    @Autowired private TaskRepository taskRepository;
    @Autowired private MilestoneRepository milestones;
    @Autowired private AllocationRepository allocations;
    @Autowired private SprintService sprints;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;

    private final LocalDate today = LocalDate.now();
    private User pm, sm, dev, admin;
    private Long workspaceId, scrumId, otherId;

    @BeforeEach void setup() {
        pm = user("Parker", "Manager", "pmp57-pm@test.invalid");
        sm = user("Sam", "Master", "pmp57-sm@test.invalid");
        dev = user("Dana", "Developer", "pmp57-dev@test.invalid");
        admin = user("Ada", "Admin", "pmp57-admin@test.invalid");
        Workspace ws = workspaces.save(Workspace.builder().name("Health").slug("health-pmp57").build());
        workspaceId = ws.getId();
        for (User u : List.of(pm, sm, dev)) {
            workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(u).role(Role.WORKSPACE_MEMBER).build());
        }
        workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(admin).role(Role.WORKSPACE_ADMIN).build());
        scrumId = projects.create(pm, workspaceId, new CreateProjectRequest("Scrum", "HLT", ProjectTemplate.SCRUM, null)).id();
        otherId = projects.create(pm, workspaceId, new CreateProjectRequest("Other", "OTH", ProjectTemplate.KANBAN, null)).id();
        member(sm, ProjectRole.SCRUM_MASTER);
        member(dev, ProjectRole.MEMBER);
        em.flush();
    }

    @Test void theSignalsMatchTheirPagesAndAProjectManagerSeesThemAll() {
        // One open task, due yesterday, linked to a milestone due two days ago: an overdue task,
        // a milestone conflict (due after the target) and an overdue milestone.
        Long taskId = tasks.create(pm, scrumId, new CreateTaskRequest("Late", TaskType.STORY, TaskPriority.MEDIUM,
                null, 3, List.of(), null)).id();
        Milestone beta = milestones.save(new Milestone(project(scrumId), "Beta", today.minusDays(2), null, pm));
        Task task = taskRepository.findById(taskId).orElseThrow();
        task.setStartDate(today.minusDays(5));
        task.setDueDate(today.minusDays(1));
        task.setMilestone(beta);
        SprintResponse sprint = sprints.create(sm, scrumId, new SprintRequest(null, "Goal", null, null, null));
        sprints.move(sm, scrumId, new MoveSprintTaskRequest(taskId, sprint.id(), null));
        sprints.start(sm, sprint.id(), null);
        overallocate(pm);

        ProjectHealthResponse result = health.health(pm, scrumId);

        assertEquals(1, result.signals().overdueTasks());
        assertEquals(1, result.signals().scheduleConflicts());
        assertEquals(1, result.signals().overallocatedPeople());
        assertEquals(List.of(beta.getId()), result.signals().overdueMilestones().stream()
                .map(ProjectHealthResponse.MilestoneRef::id).toList());
        assertEquals(sprint.id(), result.signals().activeSprint().id());
        assertNotNull(result.signals().activeSprint().burndownStatus(), "committed points give a status");
        assertEquals(Label.AT_RISK, result.label());
        assertTrue(result.reasons().containsAll(List.of(Reason.OVERDUE_MILESTONES, Reason.OVERDUE_TASKS,
                Reason.SCHEDULE_CONFLICTS, Reason.OVERALLOCATED_PEOPLE)));
    }

    @Test void aDeveloperNeitherSeesOverallocationNorGetsItInTheirLabel() {
        overallocate(pm);

        ProjectHealthResponse managers = health.health(pm, scrumId);
        ProjectHealthResponse developers = health.health(dev, scrumId);

        assertEquals(new ProjectHealthResponse.Signals(0, 0, 1, List.of(), null), managers.signals());
        assertEquals(Label.NEEDS_ATTENTION, managers.label());
        assertNull(developers.signals().overallocatedPeople());
        assertEquals(Label.HEALTHY, developers.label());
    }

    @Test void theBatchKeepsTheOrderAndLeavesOutProjectsTheCallerIsNotIn() {
        List<ProjectHealthResponse> batch = health.batch(pm, workspaceId, List.of(otherId, scrumId, otherId, 999_999L));
        assertEquals(List.of(otherId, scrumId), batch.stream().map(ProjectHealthResponse::projectId).toList());
        assertEquals(health.health(pm, scrumId), batch.get(1));

        // A workspace admin outside the project: 404 alone, left out of the batch.
        assertThrows(ResourceNotFoundException.class, () -> health.health(admin, scrumId));
        assertEquals(List.of(), health.batch(admin, workspaceId, List.of(scrumId, otherId)));
        assertThrows(BadRequestException.class, () -> health.batch(pm, workspaceId, List.of()));
    }

    @Test void aCompletedProjectShowsItsStateWithoutSignals() {
        project(scrumId).setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        em.flush();

        ProjectHealthResponse result = health.health(dev, scrumId);

        assertEquals(Label.COMPLETED, result.label());
        assertNull(result.signals());
    }

    /** 60 % here and 50 % in the other project, from today: 110 %. */
    private void overallocate(User user) {
        allocations.save(new Allocation(project(scrumId), user, null, 60, today, null, null));
        allocations.save(new Allocation(project(otherId), user, null, 50, today, null, null));
        em.flush();
    }

    private Project project(Long id) {
        return projectRepository.findById(id).orElseThrow();
    }

    private void member(User user, ProjectRole role) {
        members.save(ProjectMember.builder().project(projectRepository.getReferenceById(scrumId))
                .user(user).roles(new HashSet<>(Set.of(role))).build());
    }

    private User user(String first, String last, String email) {
        return users.save(User.builder().firstName(first).lastName(last).email(email).enabled(true).build());
    }
}
