package team.sprintory_backend.report;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectBoardService;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.report.dto.ProgressReportResponse;
import team.sprintory_backend.report.dto.ProgressReportResponse.TrendWeek;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.services.ProgressReportService;
import team.sprintory_backend.report.services.SprintReportService;
import team.sprintory_backend.report.services.WorkloadHistoryService;
import team.sprintory_backend.sprint.dto.CompleteSprintRequest;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintGoalAchieved;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.TaskResponse;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PMP-55 on real PostgreSQL: the rules that live in SQL, and the PMP-169 history order. Each method rolls back. */
@Transactional
class ReportIntegrationTest extends AbstractIntegrationTest {
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProgressReportService progress;
    @Autowired private SprintReportService sprintReports;
    @Autowired private WorkloadHistoryService workloadHistory;
    @Autowired private SprintService sprints;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private ProjectService projects;
    @Autowired private ProjectBoardService boards;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private ProjectMemberRepository members;
    @Autowired private TaskApiService tasks;
    @Autowired private TaskRepository taskRepository;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;

    private User pm, sm;
    private Long scrumId;

    @BeforeEach void setup() {
        pm = user("Parker", "Manager", "pmp55-pm@test.invalid");
        sm = user("Sam", "Master", "pmp55-sm@test.invalid");
        Workspace ws = workspaces.save(Workspace.builder().name("Reports").slug("reports-pmp55").build());
        for (User u : List.of(pm, sm)) {
            workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(u).role(Role.WORKSPACE_MEMBER).build());
        }
        scrumId = projects.create(pm, ws.getId(), new CreateProjectRequest("Scrum", "REP", ProjectTemplate.SCRUM, null)).id();
        members.save(ProjectMember.builder().project(projectRepository.getReferenceById(scrumId))
                .user(sm).roles(new HashSet<>(Set.of(ProjectRole.SCRUM_MASTER))).build());
        em.flush();
    }

    @Test void sharedTaskCountsOnceInOverallTotalsAndOnceForEachAssignee() {
        tasks.create(pm, scrumId, new CreateTaskRequest("Shared", null, null, null, 5,
                null, null, null, null, List.of(pm.getId(), sm.getId())));
        em.flush();
        em.clear();
        var report = progress.progress(pm, scrumId, null, null, null, null);
        assertEquals(1, report.summary().totalTasks());
        assertEquals(5, report.summary().totalPoints());
        assertEquals(2, report.byAssignee().size());
        assertTrue(report.byAssignee().stream().allMatch(row -> row.totalTasks() == 1 && row.totalPoints() == 5));
    }

    @Test void aTaskCompletedTwiceCountsOnceInTheWeekOfItsLastCompletion() {
        // AC 15: done on 3 November, reopened, done again on 17 November.
        TaskResponse task = createTask("Twice", 3);
        createTask("Open", 2);
        markDone(task.id());
        statusMove(task.id(), "2026-11-03T12:00:00Z");
        statusMove(task.id(), "2026-11-10T12:00:00Z");
        statusMove(task.id(), "2026-11-17T12:00:00Z");

        ProgressReportResponse report = progress.progress(pm, scrumId,
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 22), null, null);

        assertEquals(List.of(0L, 0L, 1L), report.trend().stream().map(TrendWeek::completed).toList());
        assertEquals(2, report.summary().totalTasks());
        assertEquals(1, report.summary().doneTasks());
        assertEquals(60, report.summary().percentComplete(), "3 of 5 points");
    }

    @Test void anEndedSprintStillListsATaskDeletedSinceAndHistoryIsNewestFirst() {
        TaskResponse done = createTask("Shipped", 5);
        TaskResponse open = createTask("Unfinished", 3);
        SprintResponse first = sprints.create(sm, scrumId, new SprintRequest(null, "Goal", null, null, null));
        sprints.move(sm, scrumId, new MoveSprintTaskRequest(done.id(), first.id(), null));
        sprints.move(sm, scrumId, new MoveSprintTaskRequest(open.id(), first.id(), null));
        sprints.start(sm, first.id(), null);
        markDone(done.id());
        sprints.complete(sm, first.id(), new CompleteSprintRequest(null, false, SprintGoalAchieved.PARTIALLY, null, true));
        // The API now refuses this (an ended sprint's tasks are read-only); rows deleted before 22 Dec 2026 remain.
        em.flush();
        em.createNativeQuery("update tasks set deleted_at = now() where id = :id")
                .setParameter("id", done.id()).executeUpdate();
        em.flush();
        em.clear();

        SprintReportResponse report = sprintReports.report(pm, first.id());

        assertEquals(new SprintReportResponse.Amount(1, 5), report.completed());
        assertEquals(new SprintReportResponse.Amount(1, 3), report.carriedOver());
        SprintReportResponse.Item deleted = report.tasks().completed().get(0);
        assertEquals("Shipped", deleted.title());
        assertTrue(deleted.deleted());

        // PMP-169: a later sprint comes first; a Jira-imported one without a date comes last.
        SprintResponse second = sprints.create(sm, scrumId, new SprintRequest(null, "Goal", null, null, null));
        sprints.move(sm, scrumId, new MoveSprintTaskRequest(open.id(), second.id(), null));
        sprints.start(sm, second.id(), null);
        sprints.complete(sm, second.id(), new CompleteSprintRequest(null, false, SprintGoalAchieved.NO, null, true));
        Sprint imported = new Sprint(projectRepository.getReferenceById(scrumId), 50, "Imported", "", null, null, null);
        imported.setStatus(SprintStatus.COMPLETED);
        sprintRepository.save(imported);
        em.flush();

        var history = sprints.history(pm, scrumId, PageRequest.of(0, 2));
        assertEquals(List.of(second.id(), first.id()), history.content().stream().map(SprintResponse::id).toList());
        assertEquals(3, history.totalElements());
    }

    @Test void workloadHistoryRunsOnPostgres() {
        var report = workloadHistory.history(pm, scrumId, null, null);

        assertEquals(AllocationScope.ALL, report.scope());
        assertEquals(8, report.people().get(0).weeks().size());
        assertEquals(0, report.overallocatedPeople());
    }

    /** A column move written straight into the history at a chosen time. */
    private void statusMove(Long taskId, String at) {
        jdbc.update("""
                insert into task_history (task_id, type, field, old_value, new_value, actor_id, actor_name, occurred_at)
                values (?, 'FIELD_CHANGED', 'STATUS', 'To Do', 'Done', ?, 'Parker Manager', ?)""",
                taskId, pm.getId(), Timestamp.from(Instant.parse(at)));
    }

    private void markDone(Long taskId) {
        var doneColumn = boards.get(pm, scrumId).columns().stream()
                .filter(c -> c.category() == BoardColumnCategory.DONE).findFirst().orElseThrow();
        taskRepository.findById(taskId).orElseThrow().setStatus(em.getReference(ProjectBoardColumn.class, doneColumn.id()));
        em.flush();
    }

    private TaskResponse createTask(String title, Integer estimate) {
        return tasks.create(pm, scrumId, new CreateTaskRequest(title, TaskType.STORY, TaskPriority.MEDIUM,
                null, estimate, List.of(), null));
    }

    private User user(String first, String last, String email) {
        return users.save(User.builder().firstName(first).lastName(last).email(email).enabled(true).build());
    }
}
