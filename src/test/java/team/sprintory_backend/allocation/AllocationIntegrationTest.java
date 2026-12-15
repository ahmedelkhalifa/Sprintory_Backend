package team.sprintory_backend.allocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.allocation.dto.AllocationListResponse;
import team.sprintory_backend.allocation.dto.AllocationLoadResponse;
import team.sprintory_backend.allocation.dto.AllocationRequest;
import team.sprintory_backend.allocation.dto.AllocationResponse;
import team.sprintory_backend.allocation.exceptions.AllocationConflictException;
import team.sprintory_backend.allocation.services.AllocationService;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.security.auth.AuthCookieFactory;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * docs/allocations-docs.md end to end on PostgreSQL: V25, the queries, the project lock against
 * concurrent overlapping saves (criterion 27), the clean-up on removal, and the HTTP errors.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AllocationIntegrationTest extends AbstractIntegrationTest {

    private static final LocalDate JAN_5 = LocalDate.of(2027, 1, 5);
    private static final LocalDate JAN_30 = LocalDate.of(2027, 1, 30);

    @Value("${local.server.port}") private int port;
    @Autowired private JwtService jwt;
    @Autowired private AllocationService allocations;
    @Autowired private TaskApiService tasks;
    @Autowired private ProjectService projects;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private ProjectMemberRepository projectMembers;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;

    private User pm, dev, viewer, outsider, admin;
    private Long workspaceId, projectId, otherProjectId;
    private TransactionTemplate tx;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(txManager);
        String suffix = UUID.randomUUID().toString();
        tx.executeWithoutResult(status -> {
            pm = user("pm", suffix);
            dev = user("dev", suffix);
            viewer = user("viewer", suffix);
            outsider = user("outsider", suffix);
            admin = user("admin", suffix);
            Workspace ws = workspaces.save(Workspace.builder().name("Allocation test").slug("allocation-" + suffix).build());
            workspaceId = ws.getId();
            for (User user : List.of(pm, dev, viewer, outsider, admin)) {
                workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(user)
                        .role(user.equals(admin) ? Role.WORKSPACE_ADMIN : Role.WORKSPACE_MEMBER).build());
            }
            projectId = projects.create(pm, workspaceId,
                    new CreateProjectRequest("Mobile", "MOB", ProjectTemplate.SCRUM, null)).id();
            otherProjectId = projects.create(pm, workspaceId,
                    new CreateProjectRequest("Web", "WEB", ProjectTemplate.KANBAN, null)).id();
            addMember(projectId, dev, ProjectRole.MEMBER);
            addMember(otherProjectId, dev, ProjectRole.MEMBER);
            addMember(projectId, viewer, ProjectRole.VIEWER);
        });
    }

    @AfterEach
    void cleanUp() {
        if (workspaceId == null) return;
        tx.executeWithoutResult(status -> {
            jdbc.update("delete from workspaces where id=?", workspaceId);
            for (User user : List.of(pm, dev, viewer, outsider, admin)) {
                jdbc.update("delete from email_outbox where recipient_email=?", user.getEmail());
                jdbc.update("delete from users where id=?", user.getId());
            }
        });
    }

    private User user(String name, String suffix) {
        return users.save(User.builder().firstName(name).lastName("Allocation test")
                .email(name + "-" + suffix + "@example.invalid").enabled(true).build());
    }

    private void addMember(Long project, User user, ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projectRepository.getReferenceById(project))
                .user(user).roles(new HashSet<>(Set.of(role))).build());
    }

    private AllocationResponse allocate(Long project, Long taskId, int percent, LocalDate start, LocalDate end) {
        return allocations.create(pm, project, new AllocationRequest(dev.getId(), taskId, percent, start, end, null))
                .allocation();
    }

    private long liveAllocations(Long project) {
        return jdbc.queryForObject("select count(*) from allocations where project_id=? and user_id=? "
                + "and deleted_at is null", Long.class, project, dev.getId());
    }

    @Test
    void twoOverlappingSavesAtTheSameMomentStoreOnlyOne() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> first = pool.submit(() -> race(60, ready, start));
            Future<Boolean> second = pool.submit(() -> race(40, ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS), "exactly one wins");
            assertEquals(1, liveAllocations(projectId));
        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }

    private boolean race(int percent, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            allocate(projectId, null, percent, JAN_5, JAN_30);
            return true;
        } catch (AllocationConflictException e) {
            assertEquals(ErrorCode.ALLOCATION_OVERLAP, e.getCode());
            return false;
        }
    }

    @Test
    void theLoadCheckCountsOnlyOtherActiveProjectsAndDeletedTasksAreIgnored() {
        allocate(otherProjectId, null, 50, JAN_5.minusDays(4), JAN_5.plusDays(10));
        AllocationLoadResponse load = allocations.load(pm, projectId, dev.getId(), JAN_5, JAN_30, 60, null, null);
        assertEquals(List.of(JAN_5, 60, 50, 110), List.of(load.peakDate(), load.thisProject(), load.otherProjects(),
                load.total()));

        jdbc.update("update projects set lifecycle_status='COMPLETED' where id=?", otherProjectId);
        assertEquals(60, allocations.load(pm, projectId, dev.getId(), JAN_5, JAN_30, 60, null, null).total(),
                "a completed project no longer counts");

        // a task allocation disappears with its task and comes back with it
        TaskResponse task = tasks.create(pm, projectId, new CreateTaskRequest("Fix login", TaskType.TASK, null, null,
                null, null, null));
        AllocationResponse onTask = allocate(projectId, task.id(), 25, JAN_5, JAN_30);
        assertEquals("MOB-1", onTask.task().key());
        tasks.delete(pm, projectId, task.id());
        AllocationListResponse list = allocations.list(pm, projectId);
        assertTrue(list.people().stream().filter(person -> person.user().id().equals(dev.getId())).findFirst()
                .orElseThrow().allocations().isEmpty());
        assertEquals(404, http(pm, HttpMethod.DELETE, "/api/v1/allocations/" + onTask.id(), null).status());
        tasks.restore(pm, projectId, task.id());
        assertEquals(1, allocations.listForTask(pm, task.id()).allocations().size());
    }

    @Test
    void leavingTheProjectEndsRunningAllocationsAndDeletesFutureOnes() {
        LocalDate today = LocalDate.now();
        AllocationResponse past = allocate(projectId, null, 30, today.minusDays(40), today.minusDays(20));
        AllocationResponse running = allocate(projectId, null, 60, today.minusDays(10), today.plusDays(3));
        allocate(projectId, null, 40, today.plusDays(5), null);
        allocate(otherProjectId, null, 50, today.minusDays(10), null);

        projects.removeMember(pm, projectId, dev.getId());

        assertEquals(today.minusDays(20), jdbc.queryForObject("select end_date from allocations where id=?",
                LocalDate.class, past.id()), "the past stays");
        assertEquals(today, jdbc.queryForObject("select end_date from allocations where id=?",
                LocalDate.class, running.id()));
        assertEquals(2, liveAllocations(projectId), "the future one is deleted");
        assertEquals(1, liveAllocations(otherProjectId), "other projects keep theirs");
        assertEquals(0L, jdbc.queryForObject("select count(*) from audit_log_entries where workspace_id=? "
                + "and action='ALLOCATION_DELETED'", Long.class, workspaceId), "no audit entry for the clean-up");
    }

    @Test
    void rulesAndErrorsOverHttp() {
        String list = "/api/v1/projects/" + projectId + "/allocations";
        String body = "{\"userId\":" + dev.getId() + ",\"percent\":60,\"startDate\":\"2027-01-05\",\"endDate\":\"2027-01-30\"}";
        HttpResult created = http(pm, HttpMethod.POST, list, body);
        assertEquals(201, created.status());
        assertEquals(60, created.body().get("allocation").get("percent").asInt());

        HttpResult overlap = http(admin, HttpMethod.POST, list, body.replace("2027-01-05", "2027-01-30"));
        assertEquals(409, overlap.status());
        assertEquals("ALLOCATION_OVERLAP", overlap.body().get("code").asString());
        assertEquals(400, http(pm, HttpMethod.POST, list,
                body.replace("\"userId\":" + dev.getId(), "\"userId\":" + viewer.getId())).status());
        assertEquals(400, http(pm, HttpMethod.POST, list, body.replace("\"percent\":60", "\"percent\":0")).status());
        assertEquals(403, http(dev, HttpMethod.POST, list, body).status());

        assertEquals("ALL", http(admin, HttpMethod.GET, list, null).body().get("scope").asString(),
                "workspace admin, not a member");
        assertEquals("OWN", http(dev, HttpMethod.GET, list, null).body().get("scope").asString());
        assertEquals(403, http(viewer, HttpMethod.GET, list, null).status());
        assertEquals(404, http(outsider, HttpMethod.GET, list, null).status());

        HttpResult load = http(pm, HttpMethod.GET, list + "/load?userId=" + dev.getId()
                + "&startDate=2027-01-05&percent=40", null);
        assertEquals(200, load.status());
        assertEquals(400, http(pm, HttpMethod.GET, list + "/load?userId=" + dev.getId() + "&percent=40", null).status());
        assertEquals(200, http(dev, HttpMethod.GET, "/api/v1/projects/" + projectId + "/team-capacity/summary", null)
                .status());

        // a completed project is read-only, but still readable
        jdbc.update("update projects set lifecycle_status='COMPLETED' where id=?", projectId);
        HttpResult readOnly = http(pm, HttpMethod.DELETE, "/api/v1/allocations/"
                + created.body().get("allocation").get("id").asLong(), null);
        assertEquals(409, readOnly.status());
        assertEquals("CONFLICT", readOnly.body().get("code").asString());
        assertFalse(http(pm, HttpMethod.GET, list, null).body().get("canManage").asBoolean());
    }

    @Test
    void workloadUsesProjectSharesOnlyAndHidesOtherProjectIdentities() {
        allocate(projectId, null, 60, JAN_5, JAN_30);
        allocate(otherProjectId, null, 50, LocalDate.of(2027, 1, 19), LocalDate.of(2027, 2, 13));
        TaskResponse task = tasks.create(pm, projectId, new CreateTaskRequest("Open work", TaskType.TASK, null, null,
                null, null, null));
        allocate(projectId, task.id(), 90, JAN_5, JAN_30);
        jdbc.update("insert into task_assignees(task_id,user_id) values (?,?) on conflict do nothing", task.id(), dev.getId());
        String path = "/api/v1/projects/" + projectId + "/workload";
        String week = path + "?granularity=week&from=2027-01-18&to=2027-01-24";
        HttpResult result = http(pm, HttpMethod.GET, week, null);
        assertEquals(200, result.status());
        assertEquals("ALL", result.body().get("scope").asString());
        assertEquals(2, result.body().get("people").size());
        JsonNode person = result.body().get("people").get(0);
        assertEquals(dev.getId().longValue(), person.get("userId").asLong());
        assertEquals(1, person.get("openTasks").asInt());
        JsonNode bucket = person.get("buckets").get(0);
        assertEquals(60, bucket.get("thisProject").asInt());
        assertEquals(50, bucket.get("otherProjects").asInt());
        assertEquals(110, bucket.get("total").asInt());
        assertEquals("OVERALLOCATED", bucket.get("level").asString());
        assertEquals(6, bucket.get("peakDates").size());
        assertEquals("2027-01-19", result.body().get("warnings").get(0).get("from").asString());
        assertEquals("2027-01-24", result.body().get("warnings").get(0).get("to").asString());
        assertFalse(result.body().toString().contains("WEB"));
        assertEquals("NOT_ALLOCATED", result.body().get("people").get(1).get("buckets").get(0).get("level").asString());
        HttpResult own = http(dev, HttpMethod.GET, week, null);
        assertEquals(200, own.status());
        assertEquals("OWN", own.body().get("scope").asString());
        assertEquals(1, own.body().get("people").size());
        assertEquals(403, http(viewer, HttpMethod.GET, week, null).status());
        assertEquals(404, http(outsider, HttpMethod.GET, week, null).status());
        assertEquals(404, http(admin, HttpMethod.GET, week, null).status());
        assertEquals(400, http(pm, HttpMethod.GET, path + "?granularity=day&from=2027-01-01&to=2027-03-04", null).status());
        assertEquals(400, http(pm, HttpMethod.GET, path + "?granularity=week&from=2027-01-04&to=2027-07-11", null).status());
        assertEquals(400, http(pm, HttpMethod.GET, path + "?granularity=month", null).status());
        assertEquals(400, http(pm, HttpMethod.GET, path + "?from=2027-01-01", null).status());
        assertEquals(400, http(pm, HttpMethod.GET, path + "?from=2027-02-01&to=2027-01-01", null).status());
        assertEquals(8, http(pm, HttpMethod.GET, path, null).body().get("people").get(0).get("buckets").size());
        assertEquals(28, http(pm, HttpMethod.GET, path + "?granularity=day", null).body().get("people").get(0).get("buckets").size());
        jdbc.update("update projects set lifecycle_status='COMPLETED' where id=?", projectId);
        JsonNode completed = http(dev, HttpMethod.GET, week, null).body();
        assertFalse(completed.get("canManage").asBoolean());
        assertEquals(50, completed.get("people").get(0).get("buckets").get(0).get("total").asInt());
        jdbc.update("update projects set lifecycle_status='ARCHIVED' where id=?", otherProjectId);
        assertEquals(0, http(dev, HttpMethod.GET, week, null).body().get("people").get(0).get("buckets").get(0).get("total").asInt());
    }

    @Test
    void workloadCardIncludesFutureWarningsAndDoesNotExposeThemToNonMembers() {
        LocalDate today = LocalDate.now();
        allocate(projectId, null, 60, today, null);
        AllocationResponse other = allocate(otherProjectId, null, 50, today, null);
        String path = "/api/v1/projects/" + projectId + "/team-capacity/summary";
        JsonNode all = http(pm, HttpMethod.GET, path, null).body();
        assertEquals(1, all.get("allocatedThisWeek").asInt());
        assertEquals(1, all.get("overallocatedCount").asInt());
        assertEquals(110, all.get("topLoadedThisWeek").get(0).get("total").asInt());
        JsonNode own = http(dev, HttpMethod.GET, path, null).body();
        assertEquals(60, own.get("myAllocationThisWeek").asInt());
        assertEquals(110, own.get("myPeakNext8Weeks").get("total").asInt());
        assertTrue(own.get("topLoadedThisWeek").isNull());
        JsonNode managerOnly = http(admin, HttpMethod.GET, path, null).body();
        assertTrue(managerOnly.get("workloadScope").isNull());
        assertTrue(managerOnly.get("overallocatedCount").isNull());
        allocations.delete(pm, other.id());
        assertEquals(0, http(pm, HttpMethod.GET, path, null).body().get("overallocatedCount").asInt());
        // Historical allocation from a removed member must not enter the total.
        allocate(otherProjectId, null, 50, today.minusDays(10), today.minusDays(1));
        projects.removeMember(pm, otherProjectId, dev.getId());
        String daily = "/api/v1/projects/" + projectId + "/workload?granularity=day&from=" + today.minusDays(1) + "&to=" + today.minusDays(1);
        assertEquals(0, http(dev, HttpMethod.GET, daily, null).body().get("people").get(0).get("buckets").get(0).get("total").asInt());
    }

    @Test
    void workloadWorksForKanbanAndReadOnlyRolesAndCountsOnlyOpenTopLevelTasks() {
        String path = "/api/v1/projects/" + projectId + "/workload";
        String kanban = "/api/v1/projects/" + otherProjectId + "/workload";
        allocate(projectId, null, 60, JAN_5, JAN_30);
        allocate(otherProjectId, null, 50, JAN_5, JAN_30);
        TaskResponse done = tasks.create(pm, projectId, new CreateTaskRequest("Done work", TaskType.TASK, null, null,
                null, null, null));
        TaskResponse deleted = tasks.create(pm, projectId, new CreateTaskRequest("Deleted work", TaskType.TASK, null, null,
                null, null, null));
        jdbc.update("insert into task_assignees(task_id,user_id) values (?,?),(?,?) on conflict do nothing", done.id(), dev.getId(), deleted.id(), dev.getId());
        jdbc.update("update tasks set status_column_id=(select id from project_board_columns where project_id=? and category='DONE' order by id limit 1) where id=?", projectId, done.id());
        tasks.delete(pm, projectId, deleted.id());
        String range = "?granularity=day&from=2027-01-05&to=2027-01-05";
        JsonNode kanbanPerson = http(dev, HttpMethod.GET, kanban + range, null).body().get("people").get(0);
        assertEquals(50, kanbanPerson.get("buckets").get(0).get("thisProject").asInt());
        assertEquals(60, kanbanPerson.get("buckets").get(0).get("otherProjects").asInt());
        for (ProjectRole role : List.of(ProjectRole.PRODUCT_OWNER, ProjectRole.SCRUM_MASTER)) {
            projects.setRoles(pm, projectId, dev.getId(), Set.of(role));
            JsonNode result = http(dev, HttpMethod.GET, path + range, null).body();
            assertEquals("ALL", result.get("scope").asString());
            assertFalse(result.get("canManage").asBoolean());
            assertEquals(0, result.get("people").get(0).get("openTasks").asInt());
        }
        assertEquals(62, http(pm, HttpMethod.GET, path + "?granularity=day&from=2027-01-01&to=2027-03-03", null)
                .body().get("people").get(0).get("buckets").size());
        assertEquals(26, http(pm, HttpMethod.GET, path + "?granularity=week&from=2027-01-04&to=2027-07-04", null)
                .body().get("people").get(0).get("buckets").size());
    }

    private record HttpResult(int status, JsonNode body) {}

    private HttpResult http(User user, HttpMethod method, String path, String body) {
        var request = RestClient.builder().requestFactory(new JdkClientHttpRequestFactory())
                .baseUrl("http://localhost:" + port).build().method(method).uri(path)
                .header(HttpHeaders.COOKIE, AuthCookieFactory.ACCESS_COOKIE + "=" + jwt.generateAccessToken(user.getEmail()));
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).body(body);
        return request.exchange((req, res) -> {
            byte[] bytes = res.getBody().readAllBytes();
            return new HttpResult(res.getStatusCode().value(),
                    bytes.length == 0 ? null : JsonMapper.builder().build().readTree(bytes));
        });
    }
}
