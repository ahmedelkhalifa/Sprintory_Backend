package team.sprintory_backend.ai;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.ai.dto.SuggestedPriorityResponse;
import team.sprintory_backend.ai.models.InsightFactor;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.ai.models.SuggestedAction;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.dependency.dto.DependencyCreateRequest;
import team.sprintory_backend.dependency.services.DependencyService;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateSubtaskRequest;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.SubtaskService;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PMP-197 on real PostgreSQL: the facts, the endpoint and who sees what. Each method rolls back. */
@Transactional
class PriorityIntegrationTest extends AbstractIntegrationTest {
    @Autowired private EntityManager em;
    @Autowired private WebApplicationContext web;
    @Autowired private InsightService insights;
    @Autowired private ProjectService projectService;
    @Autowired private ProjectRepository projects;
    @Autowired private TaskApiService tasks;
    @Autowired private SubtaskService subtasks;
    @Autowired private DependencyService dependencies;
    @Autowired private SprintService sprints;
    @Autowired private MilestoneRepository milestones;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;

    private final LocalDate today = LocalDate.now();
    private User po, dev, viewer, admin;
    private long projectId;

    @BeforeEach void setup() {
        Workspace workspace = workspaces.save(Workspace.builder().name("Priorities").slug("priorities-pmp197").build());
        po = person("po", workspace, Role.WORKSPACE_MEMBER);
        dev = person("dev", workspace, Role.WORKSPACE_MEMBER);
        viewer = person("viewer", workspace, Role.WORKSPACE_MEMBER);
        admin = person("admin", workspace, Role.WORKSPACE_ADMIN);
        User pm = person("pm", workspace, Role.WORKSPACE_MEMBER);
        projectId = projectService.create(pm, workspace.getId(),
                new CreateProjectRequest("Priorities", "PRI", ProjectTemplate.SCRUM, null)).id();
        addToProject(po, ProjectRole.PRODUCT_OWNER, ProjectRole.SCRUM_MASTER);
        addToProject(dev, ProjectRole.MEMBER);
        addToProject(viewer, ProjectRole.VIEWER);
        em.flush();
    }

    @Test void scoresOnlyOpenTopLevelTasksAndKeepsTheStoredOrder() {
        long plain = task("Plain", TaskType.TASK, null);
        long urgent = task("Urgent", TaskType.BUG, 1);
        long done = task("Done", TaskType.BUG, 1);
        long ended = task("Left in an ended sprint", TaskType.BUG, 1);
        subtasks.create(po, projectId, urgent, new CreateSubtaskRequest("Subtask", null, null, null));
        // A done task in between ends the chain: urgent blocks nothing, and plain is not blocked.
        dependencies.add(po, urgent, new DependencyCreateRequest(urgent, done));
        dependencies.add(po, done, new DependencyCreateRequest(done, plain));
        em.find(Task.class, done).setStatus(doneColumn());
        Sprint sprint = em.find(Sprint.class, sprints.create(po, projectId,
                new SprintRequest(null, "Goal", null, null, null)).id());
        em.find(Task.class, ended).setSprint(sprint);
        sprint.setStatus(SprintStatus.CANCELLED);
        sprint.setCompletedAt(Instant.now());
        em.flush();

        var all = list(viewer, false);

        assertEquals(List.of(urgent, plain), all.stream().map(SuggestedPriorityResponse::taskId).toList());
        assertEquals(List.of(1, 2), all.stream().map(SuggestedPriorityResponse::position).toList());
        assertEquals(0, contribution(all.get(0), "Open tasks it blocks"));
        assertFalse(all.get(1).blocked());
        assertEquals(List.of(urgent), list(viewer, true).stream().map(SuggestedPriorityResponse::taskId).toList());
        em.clear();
        assertTrue(em.find(Task.class, plain).getBacklogRank() < em.find(Task.class, urgent).getBacklogRank());
    }

    @Test void milestoneSprintAndBlockerComeFromTheirOwnFeatures() {
        long blocker = task("Blocker", TaskType.TASK, null);
        long blocked = task("Blocked", TaskType.BUG, 1);
        dependencies.add(po, blocked, new DependencyCreateRequest(blocker, blocked));
        Milestone beta = milestones.save(new Milestone(projects.getReferenceById(projectId), "Beta",
                today.minusDays(1), null, po));
        em.find(Task.class, blocked).setMilestone(beta);
        long sprintId = sprints.create(po, projectId, new SprintRequest(null, "Goal", null, null, null)).id();
        sprints.move(po, projectId, new MoveSprintTaskRequest(blocked, sprintId, null));
        sprints.start(po, sprintId, null);
        em.flush();

        var rows = list(viewer, false);
        var row = rows.get(1);

        assertEquals(blocker, rows.get(0).taskId(), "a blocker never ranks below what it blocks (priority-v2)");
        assertEquals(blocked, row.taskId());
        assertEquals(15, contribution(row, "Milestone"), "overdue");
        assertTrue(contribution(row, "Sprint") >= 5);
        assertEquals("Finish PRI-1 first.", row.hint());
        assertEquals(blocker, row.blockers().get(0).id());
        assertEquals(List.of(SourceType.TASK, SourceType.TASK, SourceType.MILESTONE, SourceType.SPRINT),
                row.explanation().sources().stream().map(source -> source.type()).toList());
    }

    @Test void everyoneSeesTheSameScoresButOnlyTheirOwnActions() {
        task("First", TaskType.TASK, null);
        task("Urgent", TaskType.BUG, 1);

        assertEquals(List.of("SET_PRIORITY", "REPRIORITIZE_TASK"), actions(po));
        assertEquals(List.of("SET_PRIORITY"), actions(dev));
        assertEquals(List.of(), actions(viewer));
        assertEquals(list(po, true).get(0).score(), list(viewer, true).get(0).score());
        // The same suggestion is an insight with the same key.
        assertEquals(list(po, true).get(0).insightKey(),
                insights.list(po, projectId, InsightType.PRIORITY, false).insights().get(0).key());
    }

    @Test void aDismissedSuggestionReturnsWhenItsDueDateChanges() {
        long urgent = task("Urgent", TaskType.BUG, 1);
        String key = list(dev, true).get(0).insightKey();
        insights.dismiss(dev, projectId, key);

        assertTrue(list(dev, true).isEmpty());
        assertTrue(list(dev, false).get(0).dismissed());
        assertEquals(1, list(po, true).size(), "dismissing is personal");

        em.find(Task.class, urgent).setDueDate(today.plusDays(2));
        em.flush();
        assertNotEquals(key, list(dev, true).get(0).insightKey());
    }

    @Test void theEndpointFollowsTheContract() throws Exception {
        task("Urgent", TaskType.BUG, 1);
        task("Plain", TaskType.TASK, null);
        var mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
        String path = "/api/v1/projects/" + projectId + "/ai/priorities";
        var caller = user(new AppUserDetails(viewer));

        mvc.perform(get(path).with(caller)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].key").value("PRI-1"))
                .andExpect(jsonPath("$.content[0].currentPriority").value("LOW"));
        mvc.perform(get(path).param("filter", "ALL").param("size", "1").param("page", "1").with(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].position").value(2))
                .andExpect(jsonPath("$.content[0].insightKey").isEmpty());
        mvc.perform(get(path).param("filter", "all").param("page", "9").with(caller)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        mvc.perform(get(path).param("filter", "wrong").with(caller)).andExpect(status().isBadRequest());
        mvc.perform(get(path).with(user(new AppUserDetails(admin)))).andExpect(status().isNotFound());
    }

    @Test void aClosedProjectHasNoSuggestions() {
        task("Urgent", TaskType.BUG, 1);
        projects.findById(projectId).orElseThrow().setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        em.flush();

        assertTrue(list(viewer, false).isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> list(admin, false));
    }

    /** The worst case for blocking: all 1,000 tasks in one chain, so the first one blocks 999. */
    @Test void aThousandOpenTasksTakeLessThanTwoSeconds() {
        em.createNativeQuery("""
                insert into tasks (project_id, task_number, task_key, title, type, priority, status_column_id,
                    board_position, backlog_rank, start_date, due_date, created_at)
                select :projectId, n, 'PRI-' || n, 'Task ' || n, 'BUG', 'LOW',
                    (select min(id) from project_board_columns where project_id = :projectId),
                    n, n, current_date, current_date + n % 20, now()
                from generate_series(1, 1000) n""").setParameter("projectId", projectId).executeUpdate();
        em.createNativeQuery("""
                insert into task_dependency (project_id, blocker_task_id, blocked_task_id, created_at)
                select a.project_id, a.id, b.id, now() from tasks a
                join tasks b on b.project_id = a.project_id and b.task_number = a.task_number + 1
                where a.project_id = :projectId""").setParameter("projectId", projectId).executeUpdate();

        long start = System.nanoTime();
        var page = insights.priorities(viewer, projectId, false, PageRequest.of(0, 100));
        long millis = (System.nanoTime() - start) / 1_000_000;

        assertEquals(1000, page.totalElements());
        assertTrue(millis < 2000, millis + " ms");
    }

    private List<SuggestedPriorityResponse> list(User user, boolean mismatchesOnly) {
        return insights.priorities(user, projectId, mismatchesOnly, PageRequest.of(0, 20)).content();
    }

    private List<String> actions(User user) {
        return list(user, true).get(0).suggestedActions().stream().map(SuggestedAction::type).toList();
    }

    private static double contribution(SuggestedPriorityResponse row, String factor) {
        return row.explanation().factors().stream().filter(f -> f.label().equals(factor))
                .mapToDouble(InsightFactor::contribution).sum();
    }

    /** Low priority: a bug due tomorrow scores 34 and should be Medium, a plain task stays Low. */
    private long task(String title, TaskType type, Integer dueIn) {
        LocalDate due = dueIn == null ? null : today.plusDays(dueIn);
        return tasks.create(po, projectId, new CreateTaskRequest(title, type, TaskPriority.LOW, null, 3,
                List.of(), null, due == null ? null : today, due)).id();
    }

    private ProjectBoardColumn doneColumn() {
        return em.createQuery("select c from ProjectBoardColumn c where c.board.id = :id and c.category = :done",
                ProjectBoardColumn.class).setParameter("id", projectId)
                .setParameter("done", BoardColumnCategory.DONE).getSingleResult();
    }

    private void addToProject(User user, ProjectRole... roles) {
        em.persist(ProjectMember.builder().project(projects.getReferenceById(projectId)).user(user)
                .roles(new HashSet<>(Set.of(roles))).build());
    }

    private User person(String name, Workspace workspace, Role role) {
        User user = users.save(User.builder().firstName(name).lastName("Priorities")
                .email("pmp197-" + name + "@test.invalid").enabled(true).build());
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user).role(role).build());
        return user;
    }
}
