package team.sprintory_backend.project.handover;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.dto.*;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.*;
import team.sprintory_backend.project.services.*;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.*;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.*;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.*;
import team.sprintory_backend.workspace.repositories.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.ZipInputStream;
import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.project.models.ProjectLifecycleState.*;
import static team.sprintory_backend.project.dto.CompleteProjectRequest.OpenTasks.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.handover.worker-enabled=false")
class ProjectLifecycleIntegrationTest extends AbstractIntegrationTest {
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;
    @Autowired private ProjectMemberRepository projectMembers;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private ProjectService projects;
    @Autowired private ProjectLifecycleService lifecycle;
    @Autowired private TaskApiService tasks;
    @Autowired private SprintService sprints;
    @Autowired private HandoverService handovers;
    @Autowired private HandoverWorker worker;
    @Autowired private AttachmentStorage storage;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;
    private User pm, dev, outsider;
    private Long workspaceId, projectId;
    private final List<String> keys = new ArrayList<>();

    @BeforeEach void fixture() {
        new TransactionTemplate(txManager).executeWithoutResult(status -> {
            pm=user("Manager"); dev=user("Member"); outsider=user("Outsider");
            var ws=workspaces.save(Workspace.builder().name("Lifecycle test").slug("lifecycle-"+UUID.randomUUID()).build());
            workspaceId=ws.getId();
            for(var u:List.of(pm,dev,outsider)) workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(u).role(Role.WORKSPACE_MEMBER).build());
            projectId=projects.create(pm,workspaceId,new CreateProjectRequest("Lifecycle test","LC",ProjectTemplate.KANBAN,null)).id();
            member(projectId,dev,ProjectRole.MEMBER);
        });
    }
    private User user(String name) { return users.save(User.builder().firstName(name).lastName("Lifecycle test")
            .email(UUID.randomUUID()+"@example.invalid").enabled(true).build()); }
    private void member(Long id,User u,ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projectRepository.getReferenceById(id)).user(u)
                .roles(new HashSet<>(Set.of(role))).build());
    }
    private Long task(String title) { return tasks.create(pm,projectId,new CreateTaskRequest(title,TaskType.TASK,TaskPriority.MEDIUM,null,null,List.of(),null)).id(); }
    @AfterEach void cleanup() {
        if(workspaceId==null) return;
        new TransactionTemplate(txManager).executeWithoutResult(status -> {
            keys.addAll(jdbc.queryForList("select h.storage_key from project_handover_jobs h join projects p on p.id=h.project_id where p.workspace_id=? and h.storage_key is not null",String.class,workspaceId));
            jdbc.update("delete from workspaces where id=?",workspaceId);
            for(var u:List.of(pm,dev,outsider)) {
                jdbc.update("delete from email_outbox where recipient_email=?",u.getEmail());
                jdbc.update("delete from users where id=?",u.getId());
            }
        });
        keys.forEach(storage::delete);
    }
    @Test void completionIsFrozenAndReopenPreservesHistory() {
        var delivered=task("Delivered");
        jdbc.update("update tasks set status_column_id=(select id from project_board_columns where project_id=? and category='DONE' limit 1) where id=?",projectId,delivered);
        var open=task("Unfinished");
        var request=new CompleteProjectRequest(CLOSE_AS_WONT_DO,"First completion");
        assertThrows(AccessDeniedException.class,()->lifecycle.complete(dev,projectId,request));
        var completed=lifecycle.complete(pm,projectId,request);
        assertEquals(COMPLETED,completed.status()); assertTrue(completed.readOnly());
        var frozen=lifecycle.summary(dev,projectId,null);
        assertEquals(1,frozen.summary().deliveredTasks()); assertEquals(1,frozen.summary().notDeliveredTasks());
        assertTrue(tasks.get(dev,projectId,open).closedAsWontDo());
        assertEquals("Project is read-only.",assertThrows(ProjectLifecycleConflictException.class,()->task("Refused")).getMessage());
        assertThrows(AccessDeniedException.class,()->lifecycle.archive(dev,projectId,null));
        assertThrows(AccessDeniedException.class,()->lifecycle.reopen(dev,projectId));
        assertThrows(AccessDeniedException.class,()->handovers.request(dev,projectId));
        assertEquals(ARCHIVED,lifecycle.archive(pm,projectId,new ArchiveProjectRequest("Finished")).status());
        assertEquals(COMPLETED,lifecycle.restore(pm,projectId).status());
        assertEquals(ACTIVE,lifecycle.reopen(pm,projectId).status());
        assertFalse(tasks.get(dev,projectId,open).closedAsWontDo());
        task("New scope");
        lifecycle.complete(pm,projectId,new CompleteProjectRequest(LEAVE_OPEN,"Second completion"));
        assertEquals(frozen,lifecycle.summary(dev,projectId,frozen.id()));
        assertEquals(2,lifecycle.history(dev,projectId).size());
        assertEquals(2,lifecycle.summary(dev,projectId,null).summary().notDeliveredTasks());
        assertTrue(jdbc.queryForObject("select count(*) from notifications where project_id=? and type='PROJECT_LIFECYCLE_CHANGED' and recipient_id=?",Long.class,projectId,dev.getId())>=5);
        assertTrue(jdbc.queryForObject("select count(*) from audit_log_entries where project_id=? and action='PROJECT_LIFECYCLE_CHANGED'",Long.class,projectId)>=5);
    }
    @Test void activeArchiveHasNoClosureAndIsHiddenByDefault() {
        var id=task("Open task");
        var archived=lifecycle.archive(pm,projectId,new ArchiveProjectRequest("Paused"));
        assertEquals(ACTIVE,archived.archivedFrom()); assertEquals("Paused",archived.archiveReason());
        assertTrue(projects.list(dev,workspaceId,null,PageRequest.of(0,20)).content().isEmpty());
        assertEquals(projectId,projects.list(dev,workspaceId,null,PageRequest.of(0,20),true).content().get(0).id());
        assertTrue(lifecycle.history(pm,projectId).isEmpty());
        assertFalse(tasks.get(dev,projectId,id).closedAsWontDo());
        assertThrows(ProjectLifecycleConflictException.class,()->handovers.request(pm,projectId));
        assertThrows(AccessDeniedException.class,()->lifecycle.restore(dev,projectId));
        assertFalse(lifecycle.restore(pm,projectId).readOnly());
        task("Editable again");
    }
    @Test void activeScrumSprintBlocksCompletionAndArchive() {
        Long scrum= new TransactionTemplate(txManager).execute(status -> {
            Long id=projects.create(pm,workspaceId,new CreateProjectRequest("Scrum test","SC",ProjectTemplate.SCRUM,null)).id();
            member(id,dev,ProjectRole.SCRUM_MASTER); return id;
        });
        var sprint=sprints.create(dev,scrum,new SprintRequest(null,"Goal",null,null,null)).id();
        var item=tasks.create(pm,scrum,new CreateTaskRequest("Sprint work",TaskType.STORY,TaskPriority.MEDIUM,null,3,List.of(),null)).id();
        sprints.move(dev,scrum,new MoveSprintTaskRequest(item,sprint,null));
        sprints.start(dev,sprint,null);
        assertEquals("Complete the active sprint first.",assertThrows(ProjectLifecycleConflictException.class,
                ()->lifecycle.complete(pm,scrum,new CompleteProjectRequest(LEAVE_OPEN,null))).getMessage());
        assertEquals("Complete the active sprint first.",assertThrows(ProjectLifecycleConflictException.class,
                ()->lifecycle.archive(pm,scrum,null)).getMessage());
    }
    @Test void workerBuildsAuthorizedExpiringZip() throws Exception {
        Long id=task("=danger");
        var temp=storage.createTempFile(); byte[] content="Exact attachment contents".getBytes(StandardCharsets.UTF_8);
        Files.write(temp,content); String key=storage.store(temp); keys.add(key);
        jdbc.update("insert into task_attachments(task_id,uploader_id,file_name,file_type,size_bytes,original_size_bytes,storage_key) values (?,?,?,?,?,?,?)",id,pm.getId(),"notes.txt","TXT",content.length,content.length,key);
        jdbc.update("insert into task_comments(task_id,author_id,body) values (?,?,?)",id,dev.getId(),"Comment body");
        lifecycle.complete(pm,projectId,new CompleteProjectRequest(LEAVE_OPEN,"<script>unsafe</script>"));
        var queued=handovers.request(pm,projectId);
        assertEquals("QUEUED",queued.status()); assertEquals(queued.id(),handovers.request(pm,projectId).id());
        worker.runOne();
        var ready=handovers.get(pm,projectId,queued.id()); assertEquals("READY",ready.status(),ready.error());
        assertNotNull(ready.downloadUrl()); assertNotNull(ready.expiresAt());
        var download=handovers.download(pm,projectId,ready.id());
        Map<String,byte[]> files=new HashMap<>();
        try(var zip=new ZipInputStream(download.resource().getInputStream())) {
            for(var e=zip.getNextEntry();e!=null;e=zip.getNextEntry()) files.put(e.getName(),zip.readAllBytes());
        }
        assertTrue(files.keySet().containsAll(Set.of("closure-summary.html","closure-summary.json","tasks.json","tasks.csv","comments.json","history.json","attachments.json")));
        assertTrue(new String(files.get("closure-summary.html"),StandardCharsets.UTF_8).contains("&lt;script&gt;"));
        assertTrue(new String(files.get("tasks.csv"),StandardCharsets.UTF_8).contains("'=danger"));
        assertArrayEquals(content,files.entrySet().stream().filter(e->e.getKey().startsWith("attachments/")).findFirst().orElseThrow().getValue());
        assertFalse(new String(files.get("attachments.json"),StandardCharsets.UTF_8).contains(key));
        assertThrows(ResourceNotFoundException.class,()->handovers.download(outsider,projectId,ready.id()));
        assertThrows(AccessDeniedException.class,()->handovers.download(dev,projectId,ready.id()));
        assertEquals(1L,jdbc.queryForObject("select count(*) from notifications where project_id=? and recipient_id=? and type='PROJECT_HANDOVER_READY'",Long.class,projectId,pm.getId()));
        jdbc.update("update project_handover_jobs set expires_at=now()-interval '1 second' where id=?",ready.id());
        assertEquals("EXPIRED",handovers.get(pm,projectId,ready.id()).status());
        assertThrows(ResourceNotFoundException.class,()->handovers.download(pm,projectId,ready.id()));
    }
}
