package team.sprintory_backend.ai;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.ai.engine.*;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.ai.repositories.InsightDismissalRepository;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.*;
import team.sprintory_backend.workspace.repositories.*;
import team.sprintory_backend.workspace.services.WorkspaceService;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Transactional
@Import(InsightIntegrationTest.Rules.class)
class InsightIntegrationTest extends AbstractIntegrationTest {
    @Autowired EntityManager em;
    @Autowired WebApplicationContext web;
    @Autowired UserRepository users;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired ProjectRepository projects;
    @Autowired ProjectService projectService;
    @Autowired WorkspaceService workspaceService;
    @Autowired InsightService insights;
    @Autowired InsightDismissalRepository dismissals;
    private User owner, viewer, outsider;
    private Workspace workspace;
    private long projectId;

    @TestConfiguration(proxyBeanMethods = false)
    static class Rules {
        @Bean InsightRule fixtureRule() { return rule(false); }
        @Bean InsightRule workloadFixtureRule() { return rule(true); }
        private static InsightRule rule(boolean workload) {
            return new InsightRule() {
                public String version() { return workload ? "fixture-workload-v1" : "fixture-v1"; }
                public boolean requiresWorkload() { return workload; }
                public List<Insight> evaluate(InsightContext c) {
                    var type = workload ? InsightType.BOTTLENECK : InsightType.PRIORITY;
                    var subject = new InsightSubject(SubjectType.TASK, 42, "Fixture task");
                    var source = new InsightSource(SourceType.TASK, 42, "Fixture task",
                            "/workspaces/" + c.workspaceSlug() + "/projects/" + c.projectId() + "/tasks/42");
                    var explanation = new InsightExplanation(List.of(new InsightFactor("Fixture", 1, 1, 80)),
                            List.of(source), version());
                    return List.of(new Insight(InsightKeys.create(type, subject, c.projectId(), version(), c.today().toString()),
                            type, workload ? InsightSeverity.CRITICAL : InsightSeverity.WARNING, 80, "Fixture", subject,
                            explanation, List.of(new SuggestedAction("Review date", "RESCHEDULE_TASK", Map.of("taskId", 42),
                            ProjectPermission.EDIT_TASKS), new SuggestedAction("Unknown", "UNKNOWN", Map.of(),
                            ProjectPermission.VIEW_WORK), new SuggestedAction("Wrong permission", "REASSIGN_TASK", Map.of("taskId", 42),
                            ProjectPermission.VIEW_WORK))));
                }
            };
        }
    }

    @BeforeEach void setup() {
        owner = person("owner"); viewer = person("viewer"); outsider = person("outsider");
        workspace = workspaces.save(Workspace.builder().name("AI fixture").slug("ai-foundation-fixture").build());
        join(owner, Role.WORKSPACE_ADMIN); join(viewer, Role.WORKSPACE_MEMBER); join(outsider, Role.WORKSPACE_ADMIN);
        projectId = projectService.create(owner, workspace.getId(),
                new CreateProjectRequest("AI fixture", "AIF", ProjectTemplate.SCRUM, null)).id();
        em.persist(ProjectMember.builder().project(projects.getReferenceById(projectId)).user(viewer)
                .roles(new HashSet<>(Set.of(ProjectRole.VIEWER))).build());
        em.flush();
    }

    @Test void restContractWithAuthenticatedCaller() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
        String path = "/api/v1/projects/" + projectId + "/ai/insights";
        var principal = user(new AppUserDetails(viewer));
        mvc.perform(get(path).with(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.insights.length()").value(1))
                .andExpect(jsonPath("$.insights[0].explanation.ruleVersion").value("fixture-v1"))
                .andExpect(jsonPath("$.insights[0].explanation.factors[0].contribution").value(80.0))
                .andExpect(jsonPath("$.insights[0].explanation.sources[0].link").isString())
                .andExpect(jsonPath("$.insights[0].suggestedActions.length()").value(0));
        String dismissal = path + "/" + priorityKey() + "/dismissal";
        mvc.perform(put(dismissal).with(principal)).andExpect(status().isNoContent());
        mvc.perform(get(path).with(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.insights.length()").value(0));
        mvc.perform(get(path).param("dismissed", "true").with(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.insights[0].dismissed").value(true));
        mvc.perform(delete(dismissal).with(principal)).andExpect(status().isNoContent());
        mvc.perform(get(path).with(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.insights.length()").value(1));
        mvc.perform(get(path).with(user(new AppUserDetails(outsider)))).andExpect(status().isNotFound());
        mvc.perform(get(path).with(principal).param("type", "INVALID")).andExpect(status().isBadRequest());
    }

    @Test void orderingVisibilityAndExplanations() {
        var all = insights.list(owner, projectId, null, false).insights();
        assertEquals(2, all.size());
        assertEquals(InsightType.BOTTLENECK, all.get(0).type());
        assertEquals(1, all.get(1).suggestedActions().size());
        var visible = insights.list(viewer, projectId, null, false).insights();
        assertEquals(1, visible.size());
        assertTrue(visible.get(0).suggestedActions().isEmpty());
        assertEquals("fixture-v1", visible.get(0).explanation().ruleVersion());
        assertEquals(1, visible.get(0).explanation().sources().size());
        assertEquals(80.0, visible.get(0).explanation().factors().get(0).contribution());
        assertTrue(insights.list(viewer, projectId, InsightType.BOTTLENECK, false).insights().isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> insights.list(outsider, projectId, null, false));
    }

    @Test void dismissalIsPersonalIdempotentAndUndoable() {
        String key = priorityKey();
        insights.dismiss(viewer, projectId, key);
        insights.dismiss(viewer, projectId, key);
        assertEquals(List.of(key), dismissals.keys(viewer.getId(), projectId));
        assertTrue(insights.list(viewer, projectId, null, false).insights().isEmpty());
        assertTrue(insights.list(viewer, projectId, null, true).insights().get(0).dismissed());
        assertEquals(1, insights.list(owner, projectId, InsightType.PRIORITY, false).insights().size());
        insights.undo(owner, projectId, key);
        assertEquals(1, dismissals.keys(viewer.getId(), projectId).size());
        insights.undo(viewer, projectId, key);
        insights.undo(viewer, projectId, key);
        assertEquals(1, insights.list(viewer, projectId, null, false).insights().size());
    }

    @Test void changedFingerprintIsNotHiddenByOldDismissal() {
        String current = priorityKey();
        String stale = InsightKeys.create(InsightType.PRIORITY, new InsightSubject(SubjectType.TASK, 42, "Fixture task"),
                projectId, "fixture-v1", "old facts");
        dismissals.dismiss(viewer.getId(), projectId, stale);
        assertNotEquals(current, stale);
        assertEquals(current, insights.list(viewer, projectId, null, false).insights().get(0).key());
        assertTrue(insights.list(viewer, projectId, null, true).insights().isEmpty());
    }

    @Test void unknownKeyCannotBeStored() {
        String unknown = InsightKeys.create(InsightType.PRIORITY, new InsightSubject(SubjectType.TASK, 42, "Fixture"),
                projectId, "fixture-v1", "unknown");
        assertThrows(ResourceNotFoundException.class, () -> insights.dismiss(viewer, projectId, unknown));
        assertTrue(dismissals.keys(viewer.getId(), projectId).isEmpty());
        assertThrows(BadRequestException.class, () -> insights.undo(viewer, projectId, "bad"));
    }

    @Test void projectRemovalCascadesDismissals() {
        insights.dismiss(viewer, projectId, priorityKey());
        projectService.removeMember(owner, projectId, viewer.getId());
        em.flush(); em.clear();
        assertTrue(dismissals.keys(viewer.getId(), projectId).isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> insights.list(viewer, projectId, null, false));
    }

    @Test void workspaceRemovalCascadesDismissals() {
        insights.dismiss(viewer, projectId, priorityKey());
        workspaceService.removeMember(owner, workspace.getId(), viewer.getId());
        em.flush(); em.clear();
        assertTrue(dismissals.keys(viewer.getId(), projectId).isEmpty());
    }

    @Test void closedProjectHasNoInsights() {
        String key = priorityKey();
        var project = projects.findById(projectId).orElseThrow();
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        project.setClosedAt(java.time.Instant.now());
        em.flush();
        assertTrue(insights.list(owner, projectId, null, false).insights().isEmpty());
        assertTrue(insights.list(owner, projectId, null, true).insights().isEmpty());
        assertThrows(ProjectLifecycleConflictException.class, () -> insights.dismiss(viewer, projectId, key));
    }

    @Autowired team.sprintory_backend.project.repositories.ProjectBoardColumnRepository boardColumns;
    @Autowired team.sprintory_backend.task.services.TaskApiService taskApi;

    @Test void realRiskMatchesTaskMarkerAndDismissal() {
        var project = projects.findById(projectId).orElseThrow();
        var columns = boardColumns.findByBoardProjectIdOrderByPositionAscIdAsc(projectId);
        var todo = columns.stream().filter(c -> c.getCategory() == BoardColumnCategory.TODO).findFirst().orElseThrow();
        var done = columns.stream().filter(c -> c.getCategory() == BoardColumnCategory.DONE).findFirst().orElseThrow();
        var today = java.time.LocalDate.now(java.time.ZoneOffset.UTC);
        var task = riskTask(project, todo, 1, today.plusDays(2));
        var blocker = riskTask(project, todo, 2, today.plusDays(8));
        em.persist(new team.sprintory_backend.dependency.models.TaskDependency(projectId, blocker.getId(), task.getId(), owner.getId()));
        em.flush();
        var risk = insights.list(viewer, projectId, InsightType.DELAY_RISK, false).insights().get(0);
        assertEquals(52, risk.score());
        assertEquals(InsightSeverity.WARNING, taskApi.get(viewer, projectId, task.getId()).riskLevel());
        assertTrue(risk.suggestedActions().isEmpty());
        insights.dismiss(viewer, projectId, risk.key());
        assertNull(taskApi.get(viewer, projectId, task.getId()).riskLevel());
        assertEquals(InsightSeverity.WARNING, taskApi.get(owner, projectId, task.getId()).riskLevel());
        insights.undo(viewer, projectId, risk.key());
        blocker.setStatus(done);
        em.flush();
        assertTrue(insights.list(viewer, projectId, InsightType.DELAY_RISK, false).insights().isEmpty());
        assertNull(taskApi.get(viewer, projectId, task.getId()).riskLevel());
    }

    private team.sprintory_backend.task.models.Task riskTask(Project project, ProjectBoardColumn column, int number,
                                                             java.time.LocalDate due) {
        var task = team.sprintory_backend.task.models.Task.builder().project(project).number(number)
                .key("AIF-" + number).title("Risk fixture " + number)
                .type(team.sprintory_backend.task.models.TaskType.TASK)
                .priority(team.sprintory_backend.task.models.TaskPriority.MEDIUM)
                .status(column).startDate(due.minusDays(10)).dueDate(due).assignee(owner).build();
        em.persist(task);
        return task;
    }

    private String priorityKey() { return insights.list(viewer, projectId, InsightType.PRIORITY, false).insights().get(0).key(); }
    private User person(String name) { return users.save(User.builder().firstName(name).lastName("AI Tester")
            .email(name + "-ai@example.com").enabled(true).build()); }
    private void join(User user, Role role) { workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user).role(role).build()); }
}
