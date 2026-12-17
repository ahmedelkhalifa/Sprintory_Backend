package team.sprintory_backend.slack.services;

import team.sprintory_backend.slack.dto.SlackChannel;
import team.sprintory_backend.slack.dto.SlackSwitches;
import team.sprintory_backend.slack.exceptions.SlackException;
import team.sprintory_backend.slack.repositories.SlackStore;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;
import team.sprintory_backend.attachment.services.AttachmentService;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.project.dto.*;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.*;
import team.sprintory_backend.project.services.*;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.*;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.*;
import team.sprintory_backend.workspace.repositories.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"app.slack.worker-enabled=false","app.slack.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=","app.frontend-url=https://sprintory.example"})
class SlackIntegrationTest extends AbstractIntegrationTest {
    @Autowired UserRepository users;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired ProjectMemberRepository projectMembers;
    @Autowired ProjectRepository projectRepository;
    @Autowired ProjectService projects;
    @Autowired ProjectLifecycleService lifecycle;
    @Autowired TaskApiService tasks;
    @Autowired SlackService slack;
    @Autowired SlackDelivery delivery;
    @Autowired SlackStore store;
    @Autowired SlackFileQueue fileQueue;
    @Autowired SlackFileDelivery fileDelivery;
    @Autowired AttachmentService attachments;
    @Autowired SlackProjectFileSource storedSource;
    @MockitoBean SlackFileClient fileClient;
    @Autowired JdbcTemplate db;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean SlackClient client;
    User pm,dev;Long workspace,project;String team;
    @BeforeEach void fixture(){
        when(client.configured()).thenReturn(true);
        when(client.authorize(anyString())).thenAnswer(i->"https://slack.com/oauth/v2/authorize?state="+i.getArgument(0));
        team="T"+UUID.randomUUID().toString().replace("-","");
        new TransactionTemplate(manager).executeWithoutResult(s->{
            pm=user("PM");dev=user("Developer");
            var ws=workspaces.save(Workspace.builder().name("Slack test").slug("slack-"+UUID.randomUUID()).build());workspace=ws.getId();
            for(var u:List.of(pm,dev))workspaceMembers.save(WorkspaceMember.builder().workspace(ws).user(u).role(Role.WORKSPACE_MEMBER).build());
            project=projects.create(pm,workspace,new CreateProjectRequest("Slack test","SL",ProjectTemplate.KANBAN,null)).id();
            projectMembers.save(ProjectMember.builder().project(projectRepository.getReferenceById(project)).user(dev).roles(new HashSet<>(Set.of(ProjectRole.MEMBER))).build());
        });
    }
    private User user(String name){return users.save(User.builder().firstName(name).lastName("Example").email(UUID.randomUUID()+"@example.invalid").enabled(true).build());}
    private SlackClient.Installation installation(String channel){return new SlackClient.Installation(team,"Test workspace",channel,"#"+channel,"https://hooks.slack.com/services/"+team+"/B1/exampleSecret","https://example.slack.com/services/B1");}
    private SlackChannel connect(String channel){String state=slack.authorize(pm,project).state();when(client.exchange(channel)).thenReturn(installation(channel));return slack.callback(pm,project,state,channel);}
    private void create(){tasks.create(pm,project,new CreateTaskRequest("Task <!channel>",TaskType.TASK,TaskPriority.MEDIUM,dev.getId(),null,List.of(),null));}
    private long count(String status){return db.queryForObject("select count(*) from slack_outbox o join slack_connection c on c.id=o.connection_id where c.project_id=? and o.status=?",Long.class,project,status);}
    private long nextJob(){return db.queryForObject("select min(o.id) from slack_outbox o join slack_connection c on c.id=o.connection_id where c.project_id=? and o.status='PENDING'",Long.class,project);}
    private void releaseRate(){db.update("update slack_channel_rate set next_at=now()-interval '1 second' where team_id=?",team);}
    @AfterEach void cleanup(){if(workspace==null)return;new TransactionTemplate(manager).executeWithoutResult(s->{db.update("delete from slack_file_team_rate where team_id=?",team);db.update("delete from slack_channel_rate where team_id=?",team);db.update("delete from workspaces where id=?",workspace);for(var u:List.of(pm,dev)){db.update("delete from email_outbox where recipient_email=?",u.getEmail());db.update("delete from users where id=?",u.getId());}});}
    @Test void oauthStateIsSingleUseBoundToActorAndRefreshKeepsSwitchesAndLimit(){
        assertThrows(AccessDeniedException.class,()->slack.authorize(dev,project));
        String state=slack.authorize(pm,project).state();when(client.exchange("C1")).thenReturn(installation("C1"));
        assertThrows(AccessDeniedException.class,()->slack.callback(dev,project,state,"C1"));
        var first=slack.callback(pm,project,state,"C1");assertTrue(first.sprintEvents());assertFalse(first.includeSubtasks());
        assertThrows(SlackException.class,()->slack.callback(pm,project,state,"C1"));
        assertThrows(AccessDeniedException.class,()->slack.disconnect(dev,project,first.id()));
        var switches=new SlackSwitches(false,true,true,true,true);slack.switches(pm,project,first.id(),switches);
        for(int i=2;i<=5;i++)connect("C"+i);
        assertEquals(first.id(),connect("C1").id());assertEquals(switches,slack.settings(dev,project).channels().get(0).switches());
        assertEquals(409,assertThrows(SlackException.class,()->connect("C6")).status());
        String encrypted=db.queryForObject("select webhook_url_encrypted from slack_connection where id=?",String.class,first.id());assertFalse(encrypted.contains("exampleSecret"));
        assertFalse(slack.settings(dev,project).toString().contains("exampleSecret"));
        String cancelled=slack.authorize(pm,project).state();slack.cancel(pm,project,cancelled);assertThrows(SlackException.class,()->slack.callback(pm,project,cancelled,"C1"));
        String expired=slack.authorize(pm,project).state();db.update("update slack_oauth_state set expires_at=now()-interval '1 second' where state_hash=?",SlackCrypto.hash(expired));assertThrows(SlackException.class,()->slack.callback(pm,project,expired,"C1"));
    }
    @Test void transactionalQueueHonorsSwitchesRollbackDisconnectAndLifecycle(){
        var a=connect("C1");var b=connect("C2");
        slack.switches(pm,project,a.id(),new SlackSwitches(true,true,true,true,false));
        create();assertEquals(1,count("PENDING"));
        new TransactionTemplate(manager).executeWithoutResult(s->{create();s.setRollbackOnly();});assertEquals(1,count("PENDING"));
        slack.disconnect(pm,project,a.id());assertEquals(0,count("PENDING"));assertEquals(1,count("CANCELLED"));
        assertNull(db.queryForObject("select webhook_url_encrypted from slack_connection where id=?",String.class,a.id()));
        slack.switches(pm,project,b.id(),new SlackSwitches(true,true,true,true,false));create();
        lifecycle.archive(pm,project,new ArchiveProjectRequest("private archive reason"));assertEquals(1,count("PENDING"));
        String payload=db.queryForObject("select message from slack_outbox where id=?",String.class,nextJob());assertTrue(payload.contains("was archived"));assertFalse(payload.contains("private archive reason"));
        assertThrows(team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException.class,()->slack.disconnect(pm,project,b.id()));
    }
    @Test void retryAndBrokenConnectionAreIsolatedFromTaskActionAndNotifyOnce(){
        var c=connect("C1");slack.switches(pm,project,c.id(),new SlackSwitches(true,true,true,true,false));create();long id=nextJob();
        when(client.send(anyString(),anyString())).thenReturn(new SlackClient.Result(SlackClient.Outcome.RETRY,"transport_error",0));
        assertTrue(delivery.deliver(id));assertEquals(1,count("PENDING"));assertEquals(1,db.queryForObject("select attempts from slack_outbox where id=?",Integer.class,id));
        db.update("update slack_outbox set next_attempt_at=now()-interval '1 second' where id=?",id);releaseRate();
        when(client.send(anyString(),anyString())).thenReturn(new SlackClient.Result(SlackClient.Outcome.BROKEN,"no_service",0));
        assertTrue(delivery.deliver(id));assertEquals("NEEDS_RECONNECTING",slack.settings(pm,project).channels().get(0).status());
        assertEquals(1L,db.queryForObject("select count(*) from notifications where project_id=? and type='SLACK_NEEDS_RECONNECTING'",Long.class,project));
        create();assertEquals(0,count("PENDING"));assertFalse(delivery.deliver(id));
        assertEquals(c.id(),connect("C1").id());releaseRate();
        when(client.send(anyString(),anyString())).thenReturn(new SlackClient.Result(SlackClient.Outcome.SENT,null,0));
        slack.test(pm,project,c.id());releaseRate();create();assertTrue(delivery.deliver(nextJob()));assertEquals(1,count("SENT"));
    }
    @Test void boardMoveQueuesOnlyDoneAndRateLimitIsSharedAcrossProjects(){
        var c=connect("C1");
        var task=tasks.create(pm,project,new CreateTaskRequest("Deliver me",TaskType.TASK,TaskPriority.MEDIUM,null,null,List.of(),null));
        assertEquals(0,count("PENDING"));
        Long done=db.queryForObject("select id from project_board_columns where project_id=? and category='DONE' order by id limit 1",Long.class,project);
        tasks.moveOnBoard(pm,project,task.id(),new team.sprintory_backend.task.dto.MoveTaskRequest(done,null));
        assertEquals(1,count("PENDING"));
        String message=db.queryForObject("select message from slack_outbox where id=?",String.class,nextJob());
        assertTrue(message.contains("was moved to Done"));
        tasks.moveOnBoard(pm,project,task.id(),new team.sprintory_backend.task.dto.MoveTaskRequest(done,null));
        assertEquals(1,count("PENDING"));
        long other=projects.create(pm,workspace,new CreateProjectRequest("Other Slack project","OS",ProjectTemplate.KANBAN,null)).id();
        when(client.exchange("other")).thenReturn(installation("C1"));
        var otherChannel=slack.callback(pm,other,slack.authorize(pm,other).state(),"other");
        when(client.send(anyString(),anyString())).thenReturn(new SlackClient.Result(SlackClient.Outcome.RATE_LIMIT,"rate_limited",120));
        assertTrue(delivery.deliver(nextJob()));
        assertEquals(429,assertThrows(SlackException.class,()->slack.test(pm,other,otherChannel.id())).status());
        assertEquals(429,assertThrows(SlackException.class,()->slack.test(pm,project,c.id())).status());
        assertTrue(db.queryForObject("select next_at>now()+interval '100 seconds' from slack_channel_rate where team_id=? and channel_id='C1'",Boolean.class,team));
    }

    @Test void fileCredentialsAreEncryptedOptInAndPreserveLegacyPatchSemantics(){
        var legacy=connect("C1");
        assertFalse(legacy.fileSync());assertEquals("REAUTH_REQUIRED",legacy.fileSyncStatus());
        var on=new SlackSwitches(true,true,true,false,false,true);
        assertEquals(ErrorCode.SLACK_FILE_SYNC_UNAVAILABLE,
                assertThrows(SlackException.class,()->slack.switches(pm,project,legacy.id(),on)).code());
        var original=installation("C1");
        String token="xoxb-fixture-secret";
        when(client.exchange("file")).thenReturn(new SlackClient.Installation(original.teamId,original.teamName,
                original.channelId,original.channelName,original.webhook,original.configuration,token));
        var ready=slack.callback(pm,project,slack.authorize(pm,project).state(),"file");
        assertEquals(legacy.id(),ready.id());assertEquals("READY",ready.fileSyncStatus());assertFalse(ready.fileSync());
        String ciphertext=db.queryForObject("select bot_token_encrypted from slack_connection where id=?",String.class,ready.id());
        assertNotNull(ciphertext);assertFalse(ciphertext.contains(token));
        var crypto=new SlackCrypto("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        assertEquals(token,crypto.decrypt(ciphertext,project+":"+team+":C1:file-token"));
        assertThrows(IllegalStateException.class,()->crypto.decrypt(ciphertext,project+":"+team+":C1"));
        assertFalse(slack.settings(dev,project).toString().contains(token));
        assertThrows(AccessDeniedException.class,()->slack.switches(dev,project,ready.id(),on));
        assertTrue(slack.switches(pm,project,ready.id(),on).fileSync());
        var legacyPatch=new SlackSwitches(false,true,true,false,false);
        assertTrue(slack.switches(pm,project,ready.id(),legacyPatch,null).fileSync());
        assertFalse(slack.switches(pm,project,ready.id(),legacyPatch,false).fileSync());
        slack.disconnect(pm,project,ready.id());
        assertNull(db.queryForObject("select bot_token_encrypted from slack_connection where id=?",String.class,ready.id()));
    }

    private SlackChannel fileChannel(String channel,boolean enabled){
        var original=installation(channel);
        when(client.exchange(channel)).thenReturn(new SlackClient.Installation(original.teamId,original.teamName,
                original.channelId,original.channelName,original.webhook,original.configuration,"xoxb-fixture-secret"));
        var c=slack.callback(pm,project,slack.authorize(pm,project).state(),channel);
        if(enabled)slack.switches(pm,project,c.id(),new SlackSwitches(true,true,true,false,false,true));
        return c;
    }
    private void enqueueFile(long source){new TransactionTemplate(manager).executeWithoutResult(s->fileQueue.enqueue(project,source));}
    private long fileJob(long connection,long source){return db.queryForObject("select id from slack_file_outbox where connection_id=? and source_file_id=?",Long.class,connection,source);}
    private String fileStatus(long job){return db.queryForObject("select status from slack_file_outbox where id=?",String.class,job);}
    private void resetFileRate(){db.update("update slack_file_team_rate set next_at=now()-interval '1 second' where team_id=?",team);}
    private SlackProjectFileSource fileSource(long source) throws java.io.IOException {
        var storage=mock(SlackProjectFileSource.class);
        when(storage.open(project,source)).thenAnswer(i->new SlackProjectFileSource.Source("example.pdf",3,new java.io.ByteArrayInputStream(new byte[]{1,2,3})));
        when(storage.exists(project,source)).thenReturn(true);
        return storage;
    }
    private void allowFileTransfer() throws java.io.IOException {
        var allocation=new SlackFileClient.Allocation("F123",java.net.URI.create("https://files.slack.com/upload/v1/fixture"));
        var ok=new SlackFileClient.Result(SlackFileClient.Outcome.OK,null,0);
        when(fileClient.allocate("xoxb-fixture-secret","example.pdf",3)).thenReturn(new SlackFileClient.Allocated(ok,allocation));
        when(fileClient.upload(eq(allocation),any(java.nio.file.Path.class),eq(3L))).thenAnswer(i->{
            assertArrayEquals(new byte[]{1,2,3},java.nio.file.Files.readAllBytes(i.getArgument(1)));
            return ok;
        });
        when(fileClient.complete(eq("xoxb-fixture-secret"),eq("F123"),anyString())).thenReturn(ok);
    }
    @Test void fileQueueIsTransactionalOptInAndDeduplicated(){
        var enabled=fileChannel("C1",true);var disabled=fileChannel("C2",false);
        new TransactionTemplate(manager).executeWithoutResult(s->{fileQueue.enqueue(project,100);s.setRollbackOnly();});
        assertEquals(0L,db.queryForObject("select count(*) from slack_file_outbox where connection_id in (?,?)",Long.class,enabled.id(),disabled.id()));
        enqueueFile(101);enqueueFile(101);enqueueFile(102);
        assertEquals(2L,db.queryForObject("select count(*) from slack_file_outbox where connection_id=?",Long.class,enabled.id()));
        assertEquals(0L,db.queryForObject("select count(*) from slack_file_outbox where connection_id=?",Long.class,disabled.id()));
        new TransactionTemplate(manager).executeWithoutResult(s->fileQueue.sourceDeleted(project,101));
        assertEquals("CANCELLED",fileStatus(fileJob(enabled.id(),101)));
        slack.switches(pm,project,enabled.id(),new SlackSwitches(true,true,true,false,false,false));
        assertEquals("CANCELLED",fileStatus(fileJob(enabled.id(),102)));
        verifyNoInteractions(fileClient);
    }
    @Test void fileTransferCommitsAllocationAndFinalShareMarkerBeforeCallingSlack() throws Exception {
        var c=fileChannel("C1",true);enqueueFile(101);long job=fileJob(c.id(),101);
        var source=fileSource(101);allowFileTransfer();
        when(fileClient.complete("xoxb-fixture-secret","F123","C1")).thenAnswer(i->{
            assertEquals("COMPLETING",fileStatus(job));
            assertEquals("F123",db.queryForObject("select slack_file_id from slack_file_outbox where id=?",String.class,job));
            return new SlackFileClient.Result(SlackFileClient.Outcome.OK,null,0);
        });
        assertTrue(fileDelivery.deliver(job,source));assertEquals("SENT",fileStatus(job));
        assertFalse(fileDelivery.deliver(job,source));
        verify(fileClient,times(1)).complete("xoxb-fixture-secret","F123","C1");
        verify(source).open(project,101);
        assertEquals(0,count("PENDING")); // File shares do not create webhook messages.
    }
    @Test void ambiguousCompletionAndExpiredFinalMarkerAreNeverRetried() throws Exception {
        var c=fileChannel("C1",true);enqueueFile(101);long job=fileJob(c.id(),101);
        var source=fileSource(101);allowFileTransfer();
        when(fileClient.complete("xoxb-fixture-secret","F123","C1")).thenReturn(new SlackFileClient.Result(SlackFileClient.Outcome.UNCERTAIN,"completion_unconfirmed",0));
        assertTrue(fileDelivery.deliver(job,source));assertEquals("UNCERTAIN",fileStatus(job));
        assertFalse(fileDelivery.deliver(job,source));
        enqueueFile(102);long expired=fileJob(c.id(),102);
        db.update("update slack_file_outbox set status='COMPLETING',attempts=1,slack_file_id='F999',claim_token=?,lease_until=now()-interval '1 second' where id=?",UUID.randomUUID(),expired);
        fileQueue.cleanup();assertEquals("UNCERTAIN",fileStatus(expired));
        assertFalse(fileDelivery.deliver(expired,source));
        verify(fileClient,times(1)).complete(anyString(),anyString(),anyString());
    }
    @Test void fileCredentialFailureDoesNotBreakWebhookAndNotifiesOnce() throws Exception {
        var c=fileChannel("C1",true);enqueueFile(101);enqueueFile(102);long job=fileJob(c.id(),101);
        var source=fileSource(101);
        when(fileClient.allocate(anyString(),anyString(),anyLong())).thenReturn(new SlackFileClient.Allocated(new SlackFileClient.Result(SlackFileClient.Outcome.REAUTH_REQUIRED,"file_credentials_rejected",0),null));
        assertTrue(fileDelivery.deliver(job,source));assertEquals("FAILED",fileStatus(job));
        assertEquals("CANCELLED",fileStatus(fileJob(c.id(),102)));
        var updated=slack.settings(pm,project).channels().get(0);
        assertEquals("CONNECTED",updated.status());assertEquals("REAUTH_REQUIRED",updated.fileSyncStatus());assertTrue(updated.fileSync());
        assertNull(db.queryForObject("select bot_token_encrypted from slack_connection where id=?",String.class,c.id()));
        assertEquals(1L,db.queryForObject("select count(*) from notifications where project_id=? and type='SLACK_FILE_SYNC_NEEDS_ATTENTION'",Long.class,project));
        enqueueFile(103);
        assertEquals(2L,db.queryForObject("select count(*) from slack_file_outbox where connection_id=?",Long.class,c.id()));
        when(client.send(anyString(),anyString())).thenReturn(new SlackClient.Result(SlackClient.Outcome.SENT,null,0));
        slack.test(pm,project,c.id());
        verify(client).send(anyString(),anyString());
    }
    @Test void rateLimitReschedulesAndRemovalBeforeFinalShareCancels() throws Exception {
        var c=fileChannel("C1",true);enqueueFile(101);long job=fileJob(c.id(),101);
        var source=fileSource(101);
        when(fileClient.allocate(anyString(),anyString(),anyLong())).thenReturn(new SlackFileClient.Allocated(new SlackFileClient.Result(SlackFileClient.Outcome.RATE_LIMIT,"rate_limited",120),null));
        assertTrue(fileDelivery.deliver(job,source));assertEquals("PENDING",fileStatus(job));
        assertTrue(db.queryForObject("select next_at>now()+interval '100 seconds' from slack_file_team_rate where team_id=?",Boolean.class,team));
        assertTrue(db.queryForObject("select next_attempt_at>now()+interval '100 seconds' from slack_file_outbox where id=?",Boolean.class,job));
        resetFileRate();db.update("update slack_file_outbox set next_attempt_at=now()-interval '1 second' where id=?",job);
        allowFileTransfer();when(source.exists(project,101)).thenReturn(true,false);
        assertTrue(fileDelivery.deliver(job,source));assertEquals("CANCELLED",fileStatus(job));
        verify(fileClient,never()).complete(anyString(),anyString(),anyString());
    }
    @Test void projectAndWorkspaceClosureCancelEvenIfReopenedBeforeWorkerPolls(){
        var c=fileChannel("C1",true);enqueueFile(101);long first=fileJob(c.id(),101);
        // Direct database updates exercise the same triggers for all lifecycle writers.
        // Use workspace archive/restore without altering project lifecycle invariants.
        db.update("update workspaces set archived_at=now() where id=?",workspace);
        db.update("update workspaces set archived_at=null where id=?",workspace);
        assertEquals("CANCELLED",fileStatus(first));
        enqueueFile(102);long second=fileJob(c.id(),102);
        lifecycle.archive(pm,project,new ArchiveProjectRequest("File closure test"));
        assertEquals("CANCELLED",fileStatus(second));
    }
    @Test void concurrentFileWorkersCannotClaimSameJob() throws Exception {
        var c=fileChannel("C1",true);enqueueFile(101);long job=fileJob(c.id(),101);
        var source=fileSource(101);allowFileTransfer();
        var entered=new java.util.concurrent.CountDownLatch(1);var proceed=new java.util.concurrent.CountDownLatch(1);
        var allocation=new SlackFileClient.Allocation("F123",java.net.URI.create("https://files.slack.com/upload/v1/fixture"));
        when(fileClient.allocate(anyString(),anyString(),anyLong())).thenAnswer(i->{
            entered.countDown();assertTrue(proceed.await(10,java.util.concurrent.TimeUnit.SECONDS));
            return new SlackFileClient.Allocated(new SlackFileClient.Result(SlackFileClient.Outcome.OK,null,0),allocation);
        });
        var executor=java.util.concurrent.Executors.newSingleThreadExecutor();
        try{
            var first=executor.submit(()->fileDelivery.deliver(job,source));
            assertTrue(entered.await(10,java.util.concurrent.TimeUnit.SECONDS));
            assertFalse(fileDelivery.deliver(job,source));proceed.countDown();
            assertTrue(first.get(10,java.util.concurrent.TimeUnit.SECONDS));assertEquals("SENT",fileStatus(job));
        }finally{proceed.countDown();executor.shutdownNow();}
        verify(fileClient,times(1)).allocate(anyString(),anyString(),anyLong());
        verify(fileClient,times(1)).complete(anyString(),anyString(),anyString());
    }

    private static final byte[] PROJECT_PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII);

    private MockMultipartFile projectPdf() {
        return new MockMultipartFile("files", "example.pdf", "application/pdf", PROJECT_PDF);
    }

    @Test
    void realProjectUploadIsQueuedAndSharedOnlyToEnabledChannel() throws Exception {
        var enabled = fileChannel("C1", true);
        var disabled = fileChannel("C2", false);
        var uploaded = attachments.uploadProjectFiles(pm, project, List.of(projectPdf())).get(0);
        long job = fileJob(enabled.id(), uploaded.id());
        assertEquals("PENDING", fileStatus(job));
        assertEquals(0L, db.queryForObject("select count(*) from slack_file_outbox where connection_id=?", Long.class, disabled.id()));
        assertFalse(storedSource.exists(project + Long.MAX_VALUE / 2, uploaded.id()));
        assertNull(storedSource.open(project + Long.MAX_VALUE / 2, uploaded.id()));
        assertTrue(storedSource.exists(project, uploaded.id()));
        var allocation = new SlackFileClient.Allocation("F123", java.net.URI.create("https://files.slack.com/upload/v1/fixture"));
        var ok = new SlackFileClient.Result(SlackFileClient.Outcome.OK, null, 0);
        when(fileClient.allocate("xoxb-fixture-secret", "example.pdf", PROJECT_PDF.length))
                .thenReturn(new SlackFileClient.Allocated(ok, allocation));
        when(fileClient.upload(eq(allocation), any(java.nio.file.Path.class), eq((long) PROJECT_PDF.length)))
                .thenAnswer(i -> {
                    assertArrayEquals(PROJECT_PDF, java.nio.file.Files.readAllBytes(i.getArgument(1)));
                    return ok;
                });
        when(fileClient.complete("xoxb-fixture-secret", "F123", "C1")).thenReturn(ok);
        assertTrue(fileDelivery.deliver(job, storedSource));
        assertEquals("SENT", fileStatus(job));
        verify(fileClient, times(1)).complete("xoxb-fixture-secret", "F123", "C1");
        verify(fileClient, never()).complete(anyString(), anyString(), eq("C2"));
        attachments.deleteProjectFile(pm, uploaded.id());
        assertFalse(storedSource.exists(project, uploaded.id()));
        assertEquals("SENT", fileStatus(job)); // Already shared Slack copies remain.
    }

    @Test
    void actualProjectFileRollbackAndDeleteAreTransactionalWithQueue() throws java.io.IOException {
        var channel = fileChannel("C1", true);
        var tx = new TransactionTemplate(manager);
        Long rolledBack = tx.execute(s -> {
            var uploaded = attachments.uploadProjectFiles(pm, project, List.of(projectPdf())).get(0);
            assertEquals("PENDING", fileStatus(fileJob(channel.id(), uploaded.id())));
            s.setRollbackOnly();
            return uploaded.id();
        });
        assertFalse(storedSource.exists(project, rolledBack));
        assertEquals(0L, db.queryForObject("select count(*) from slack_file_outbox where connection_id=?", Long.class, channel.id()));
        var file = attachments.uploadProjectFiles(pm, project, List.of(projectPdf())).get(0);
        long job = fileJob(channel.id(), file.id());
        tx.executeWithoutResult(s -> {
            attachments.deleteProjectFile(pm, file.id());
            assertEquals("CANCELLED", fileStatus(job));
            s.setRollbackOnly();
        });
        assertEquals("PENDING", fileStatus(job));
        assertTrue(storedSource.exists(project, file.id()));
        attachments.deleteProjectFile(pm, file.id());
        assertEquals("CANCELLED", fileStatus(job));
        assertFalse(storedSource.exists(project, file.id()));
        verifyNoInteractions(fileClient);
    }

    @Test
    void fileDeliveryUsesTheProjectUploadLimit() throws Exception {
        var c = fileChannel("C1", true);
        enqueueFile(101);
        var source = mock(SlackProjectFileSource.class);
        assertEquals(20L * 1024 * 1024, SlackFileDelivery.MAX_SPOOL_BYTES);
        when(source.open(project, 101)).thenReturn(new SlackProjectFileSource.Source("large.pdf",
                AttachmentService.MAX_FILE_BYTES + 1, new java.io.ByteArrayInputStream(new byte[0])));
        long job = fileJob(c.id(), 101);
        assertTrue(fileDelivery.deliver(job, source));
        assertEquals("FAILED", fileStatus(job));
        assertEquals("source_size_limit", db.queryForObject("select last_error from slack_file_outbox where id=?", String.class, job));
        verifyNoInteractions(fileClient);
    }
}
