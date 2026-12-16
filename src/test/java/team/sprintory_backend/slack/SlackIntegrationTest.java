package team.sprintory_backend.slack;

import org.junit.jupiter.api.*;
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
    private SlackStore.Channel connect(String channel){String state=slack.authorize(pm,project).state();when(client.exchange(channel)).thenReturn(installation(channel));return slack.callback(pm,project,state,channel);}
    private void create(){tasks.create(pm,project,new CreateTaskRequest("Task <!channel>",TaskType.TASK,TaskPriority.MEDIUM,dev.getId(),null,List.of(),null));}
    private long count(String status){return db.queryForObject("select count(*) from slack_outbox o join slack_connection c on c.id=o.connection_id where c.project_id=? and o.status=?",Long.class,project,status);}
    private long nextJob(){return db.queryForObject("select min(o.id) from slack_outbox o join slack_connection c on c.id=o.connection_id where c.project_id=? and o.status='PENDING'",Long.class,project);}
    private void releaseRate(){db.update("update slack_channel_rate set next_at=now()-interval '1 second' where team_id=?",team);}
    @AfterEach void cleanup(){if(workspace==null)return;new TransactionTemplate(manager).executeWithoutResult(s->{db.update("delete from slack_channel_rate where team_id=?",team);db.update("delete from workspaces where id=?",workspace);for(var u:List.of(pm,dev)){db.update("delete from email_outbox where recipient_email=?",u.getEmail());db.update("delete from users where id=?",u.getId());}});}
    @Test void oauthStateIsSingleUseBoundToActorAndRefreshKeepsSwitchesAndLimit(){
        assertThrows(AccessDeniedException.class,()->slack.authorize(dev,project));
        String state=slack.authorize(pm,project).state();when(client.exchange("C1")).thenReturn(installation("C1"));
        assertThrows(AccessDeniedException.class,()->slack.callback(dev,project,state,"C1"));
        var first=slack.callback(pm,project,state,"C1");assertTrue(first.sprintEvents());assertFalse(first.includeSubtasks());
        assertThrows(SlackException.class,()->slack.callback(pm,project,state,"C1"));
        assertThrows(AccessDeniedException.class,()->slack.disconnect(dev,project,first.id()));
        var switches=new SlackStore.Switches(false,true,true,true,true);slack.switches(pm,project,first.id(),switches);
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
        slack.switches(pm,project,a.id(),new SlackStore.Switches(true,true,true,true,false));
        create();assertEquals(1,count("PENDING"));
        new TransactionTemplate(manager).executeWithoutResult(s->{create();s.setRollbackOnly();});assertEquals(1,count("PENDING"));
        slack.disconnect(pm,project,a.id());assertEquals(0,count("PENDING"));assertEquals(1,count("CANCELLED"));
        assertNull(db.queryForObject("select webhook_url_encrypted from slack_connection where id=?",String.class,a.id()));
        slack.switches(pm,project,b.id(),new SlackStore.Switches(true,true,true,true,false));create();
        lifecycle.archive(pm,project,new ArchiveProjectRequest("private archive reason"));assertEquals(1,count("PENDING"));
        String payload=db.queryForObject("select message from slack_outbox where id=?",String.class,nextJob());assertTrue(payload.contains("was archived"));assertFalse(payload.contains("private archive reason"));
        assertThrows(team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException.class,()->slack.disconnect(pm,project,b.id()));
    }
    @Test void retryAndBrokenConnectionAreIsolatedFromTaskActionAndNotifyOnce(){
        var c=connect("C1");slack.switches(pm,project,c.id(),new SlackStore.Switches(true,true,true,true,false));create();long id=nextJob();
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
        var on=new SlackStore.Switches(true,true,true,false,false,true);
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
        var legacyPatch=new SlackStore.Switches(false,true,true,false,false);
        assertTrue(slack.switches(pm,project,ready.id(),legacyPatch,null).fileSync());
        assertFalse(slack.switches(pm,project,ready.id(),legacyPatch,false).fileSync());
        slack.disconnect(pm,project,ready.id());
        assertNull(db.queryForObject("select bot_token_encrypted from slack_connection where id=?",String.class,ready.id()));
    }

}
