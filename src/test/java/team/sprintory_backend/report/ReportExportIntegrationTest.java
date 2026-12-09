package team.sprintory_backend.report;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.*;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.security.auth.AuthCookieFactory;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.sprint.dto.*;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.*;
import team.sprintory_backend.workspace.repositories.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Actual HTTP, committed test fixtures, PostgreSQL, rendering and R05 audit. Never production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReportExportIntegrationTest extends AbstractIntegrationTest {
    @Value("${local.server.port}") private int port;
    @Autowired private JwtService jwt;
    @Autowired private SprintService sprints;
    @Autowired private TaskApiService tasks;
    @Autowired private ProjectService projects;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private ProjectMemberRepository projectMembers;
    @Autowired private UserRepository users;
    @Autowired private WorkspaceRepository workspaces;
    @Autowired private WorkspaceMemberRepository workspaceMembers;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;
    private TransactionTemplate tx;
    private User pm, sm, dev, viewer, outsider, admin;
    private Long workspaceId, projectId, foreignProjectId, sprintId, taskId;
    private String suffix;

    @BeforeEach void setup() {
        tx = new TransactionTemplate(txManager);
        suffix = UUID.randomUUID().toString();
        tx.executeWithoutResult(status -> {
            pm=user("Manager"); sm=user("ScrumMaster"); dev=user("Developer"); viewer=user("Viewer"); outsider=user("Outsider"); admin=user("Admin");
            Workspace ws=workspaces.save(Workspace.builder().name("Report export test").slug("exports-"+suffix).build());
            workspaceId=ws.getId();
            for (User user:List.of(pm,sm,dev,viewer,outsider,admin)) workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(user).role(user==admin?Role.WORKSPACE_ADMIN:Role.WORKSPACE_MEMBER).build());
            projectId=projects.create(pm,workspaceId,new CreateProjectRequest("Report export test","EXP",ProjectTemplate.SCRUM,null)).id();
            foreignProjectId=projects.create(pm,workspaceId,new CreateProjectRequest("Other project","OTHER",ProjectTemplate.SCRUM,null)).id();
            member(projectId,sm,ProjectRole.SCRUM_MASTER); member(projectId,dev,ProjectRole.MEMBER); member(projectId,viewer,ProjectRole.VIEWER);
            member(foreignProjectId,sm,ProjectRole.SCRUM_MASTER);
        });
        var task=tasks.create(pm,projectId,new CreateTaskRequest("=SUM(Ünal's façade)",TaskType.STORY,TaskPriority.MEDIUM,dev.getId(),3,List.of(),null));
        taskId=task.id();
        sprintId=sprints.create(sm,projectId,new SprintRequest(null,"Goal",null,null,null)).id();
        sprints.move(sm,projectId,new MoveSprintTaskRequest(taskId,sprintId,null));
        sprints.start(sm,sprintId,null);
    }
    private User user(String name) { return users.save(User.builder().firstName(name).lastName("Export test").email(name+"-"+suffix+"@example.invalid").enabled(true).build()); }
    private void member(Long project,User user,ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projectRepository.getReferenceById(project)).user(user).roles(new HashSet<>(Set.of(role))).build());
    }
    @AfterEach void cleanup() {
        if (workspaceId==null) return;
        tx.executeWithoutResult(status -> {
            jdbc.update("delete from workspaces where id=?",workspaceId);
            for (User user:List.of(pm,sm,dev,viewer,outsider,admin)) {
                jdbc.update("delete from email_outbox where recipient_email=?",user.getEmail());
                jdbc.update("delete from users where id=?",user.getId());
            }
        });
    }
    private record Download(int status, HttpHeaders headers, byte[] body) {
        String text() { return new String(body, StandardCharsets.UTF_8); }
    }
    private Download request(User user,String path) {
        var request=RestClient.builder().requestFactory(new JdkClientHttpRequestFactory()).baseUrl("http://localhost:"+port).build().get().uri(path);
        if(user!=null) request.header(HttpHeaders.COOKIE,AuthCookieFactory.ACCESS_COOKIE+"="+jwt.generateAccessToken(user.getEmail()));
        return request.exchange((req,res)->new Download(res.getStatusCode().value(),res.getHeaders(),res.getBody().readAllBytes()));
    }
    private String path(String report,String format) { return "/api/v1/projects/"+projectId+"/reports/"+report+"/export?format="+format; }
    private String sprintPath(String format) { return "/api/v1/sprints/"+sprintId+"/report/export?format="+format; }
    private static Map<String,String> unzip(Download result) throws Exception {
        assertEquals(200,result.status(),result.text());
        assertEquals("application/zip",result.headers().getContentType().toString());
        assertTrue(result.headers().getContentDisposition().getFilename().endsWith(".zip"));
        Map<String,String> files=new HashMap<>();
        try(var zip=new ZipInputStream(new ByteArrayInputStream(result.body()))) {
            for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry()) files.put(entry.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));
        }
        return files;
    }
    private static String pdf(Download result) throws Exception {
        assertEquals(200,result.status(),result.status()==200?"":result.text());
        assertEquals("application/pdf",result.headers().getContentType().toString());
        assertTrue(result.headers().getContentDisposition().getFilename().endsWith(".pdf"));
        try(var parsed=Loader.loadPDF(result.body())) { return new PDFTextStripper().getText(parsed); }
    }
    private void entry(User actor,String note) {
        jdbc.update("insert into time_entry(workspace_id,project_id,task_id,user_id,work_date,minutes,note) values (?,?,?,?,?,30,?)",workspaceId,projectId,taskId,actor.getId(),LocalDate.now().minusDays(1),note);
    }
    private long auditCount() {
        return jdbc.queryForObject("select count(*) from audit_log_entries where project_id=? and action='REPORT_EXPORTED'",Long.class,projectId);
    }
    @Test void allSixCsvEndpointsAndAudit() throws Exception {
        entry(pm,"manager note");
        assertTrue(unzip(request(pm,path("progress","csv")+"&sprintId="+sprintId)).get("summary.csv").contains("Total tasks,1"));
        assertTrue(unzip(request(pm,sprintPath("csv"))).get("info.csv").contains("In progress, numbers may change"));
        assertTrue(unzip(request(pm,path("burndown","csv")+"&sprintId="+sprintId+"&unit=tasks&days=calendar")).get("info.csv").contains("Unit,TASKS"));
        var velocity=request(pm,path("velocity","csv")+"&limit=6");
        assertEquals(200,velocity.status(),velocity.text()); assertTrue(velocity.headers().getContentType().toString().startsWith("text/csv"));
        assertTrue(velocity.text().contains("Average velocity"));
        assertTrue(unzip(request(pm,path("time","csv")+"&groupBy=day")).get("entries.csv").contains("manager note"));
        assertTrue(unzip(request(pm,path("workload-history","csv"))).get("info.csv").contains("Based on allocations as they are now"));
        assertEquals(6,auditCount());
        assertEquals(1L,jdbc.queryForObject("select count(*) from audit_log_entries e join audit_log_changes c on c.entry_id=e.id where e.project_id=? and e.action='REPORT_EXPORTED' and c.field='Group by' and c.new_value='day'",Long.class,projectId));
    }
    @Test void allSixPdfEndpoints() throws Exception {
        entry(dev,"developer note");
        assertTrue(pdf(request(pm,path("progress","pdf"))).contains("Progress"));
        assertTrue(pdf(request(pm,sprintPath("pdf"))).contains("In progress, numbers may change"));
        assertTrue(pdf(request(pm,path("burndown","pdf")+"&sprintId="+sprintId)).contains("Burndown"));
        assertTrue(pdf(request(pm,path("velocity","pdf"))).contains("Velocity"));
        assertTrue(pdf(request(dev,path("time","pdf"))).contains("Contains personal data."));
        assertTrue(pdf(request(pm,path("workload-history","pdf"))).contains("Based on allocations as they are now"));
        assertEquals(6,auditCount());
    }
    @Test void rolesAndFiltersAreEnforcedServerSide() throws Exception {
        entry(pm,"private-manager-note"); entry(dev,"private-dev-note");
        var own=unzip(request(dev,path("time","csv")+"&userId="+pm.getId()));
        assertTrue(own.get("entries.csv").contains("private-dev-note"));
        assertFalse(own.toString().contains("private-manager-note"));
        assertTrue(own.get("info.csv").contains("User ID,"+dev.getId()));
        var all=unzip(request(pm,path("time","csv")));
        assertTrue(all.get("entries.csv").contains("private-manager-note"));
        assertTrue(all.get("entries.csv").contains("private-dev-note"));
        assertTrue(unzip(request(viewer,path("time","csv"))).get("summary.csv").contains("0,0,0"));
        var workload=unzip(request(dev,path("workload-history","csv")));
        assertTrue(workload.get("people.csv").contains("Developer Export test"));
        assertFalse(workload.get("people.csv").contains("Manager Export test"));
        assertEquals(403,request(viewer,path("workload-history","csv")).status());
        assertEquals(404,request(outsider,path("progress","csv")).status());
        assertEquals(404,request(admin,path("velocity","csv")).status());
        assertEquals(401,request(null,path("progress","csv")).status());
        long foreignSprint=sprints.create(sm,foreignProjectId,new SprintRequest(null,null,null,null,null)).id();
        assertEquals(404,request(pm,path("burndown","csv")+"&sprintId="+foreignSprint).status());
        assertEquals(400,request(pm,path("progress","xlsx")).status());
        assertEquals(400,request(pm,path("time","csv")+"&groupBy=bad").status());
        assertEquals(4,auditCount());
    }
    @Test void csvExportsEveryMatchingEntryInsteadOfTheScreenPage() throws Exception {
        jdbc.update("""
            insert into time_entry(workspace_id,project_id,task_id,user_id,work_date,minutes,note)
            select ?,?,?,?,current_date-1-(i/1000),1,'entry-'||i from generate_series(1,3000) i
            """,workspaceId,projectId,taskId,dev.getId());
        var csv=unzip(request(pm,path("time","csv")+"&page=4&size=1&groupBy=day"));
        assertEquals(3001,csv.get("entries.csv").lines().count());
        assertTrue(csv.get("summary.csv").contains("3000,3000,50"));
        assertTrue(csv.get("entries.csv").contains("'=SUM(Ünal's façade)"));
        assertTrue(csv.get("entries.csv").contains("entry-3000"));
        assertTrue(csv.get("entries.csv").contains("entry-1"));
    }
    @Test void completedArchivedAndRateLimit() throws Exception {
        for (String lifecycle:List.of("COMPLETED","ARCHIVED")) {
            jdbc.update("update projects set lifecycle_status=?,closed_at=now() where id=?",lifecycle,projectId);
            assertEquals(200,request(pm,path("progress","csv")).status());
        }
        for(int i=0;i<8;i++) assertEquals(200,request(pm,path("progress","csv")).status());
        var rejected=request(pm,path("progress","csv"));
        assertEquals(429,rejected.status(),rejected.text());
        assertTrue(rejected.text().contains("Too many exports, try again in a minute."));
        assertEquals(10,auditCount());
    }
    @Test @EnabledIfSystemProperty(named="sprintory.reports.performance",matches="true")
    void progressPerformanceWithOneThousandTasks() throws Exception {
        jdbc.update("""
            insert into tasks(project_id,task_number,task_key,title,type,priority,status_column_id,estimate,board_position,backlog_rank,created_at)
            select t.project_id,i,'EXP-'||i,'Synthetic task '||i,'TASK','MEDIUM',t.status_column_id,3,i*1000000::bigint,i*1000000::bigint,now()
            from tasks t cross join generate_series(2,1000) i where t.id=?
            """,taskId);
        // Warm JVM and renderer once, then check the user-facing generation targets.
        assertEquals(200,request(pm,path("progress","pdf")).status());
        long start=System.nanoTime(); var pdf=request(pm,path("progress","pdf"));
        long pdfMillis=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start); assertEquals(200,pdf.status());
        start=System.nanoTime(); var csv=request(pm,path("progress","csv"));
        long csvMillis=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start); assertEquals(200,csv.status());
        System.out.printf("PMP-180 Progress 1000 tasks: PDF %d ms, CSV %d ms%n",pdfMillis,csvMillis);
        assertTrue(pdfMillis<5000,"PDF ms: "+pdfMillis); assertTrue(csvMillis<3000,"CSV ms: "+csvMillis);
        assertTrue(unzip(csv).get("summary.csv").contains("Total tasks,1000"));
    }
}
