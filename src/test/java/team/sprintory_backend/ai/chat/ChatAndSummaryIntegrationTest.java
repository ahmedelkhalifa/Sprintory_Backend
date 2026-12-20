package team.sprintory_backend.ai.chat;

import org.junit.jupiter.api.*;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.ai.agent.dto.ApplyProposalRequest;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.ai.agent.services.FakeChatModel;
import team.sprintory_backend.ai.chat.services.ConversationService;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.Kind;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.Mode;
import team.sprintory_backend.ai.summary.services.SummaryService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.sprint.dto.CancelSprintRequest;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;

import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@TestPropertySource(properties="spring.ai.model.chat=fake")
class ChatAndSummaryIntegrationTest extends AbstractIntegrationTest {
    @Autowired ConversationService chat;
    @Autowired SummaryService summaries;
    @Autowired FakeChatModel fake;
    @Autowired JdbcTemplate db;
    @Autowired UserRepository users;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired ProjectRepository projects;
    @Autowired ProjectMemberRepository members;
    @Autowired ProjectService projectService;
    @Autowired TaskApiService tasks;
    @Autowired SprintService sprints;
    @Autowired ProposalService proposals;
    private User owner,viewer,admin;
    private Workspace workspace;
    private long project;

    @BeforeEach
    void setup() {
        fake.clear();
        owner=person("owner"); viewer=person("viewer"); admin=person("admin");
        workspace=workspaces.save(Workspace.builder().name("Chat fixture").slug("chat-"+UUID.randomUUID()).build());
        join(owner,Role.WORKSPACE_ADMIN); join(viewer,Role.WORKSPACE_MEMBER); join(admin,Role.WORKSPACE_ADMIN);
        project=projectService.create(owner,workspace.getId(),
                new CreateProjectRequest("Chat project","CHA",ProjectTemplate.SCRUM,null)).id();
        members.save(ProjectMember.builder().project(projects.getReferenceById(project)).user(viewer)
                .roles(new HashSet<>(Set.of(ProjectRole.VIEWER))).build());
    }

    @AfterEach
    void cleanup() {
        fake.clear();
        if(workspace!=null) db.update("delete from workspaces where id=?",workspace.getId());
    }

    @Test
    void chatPersistsTurnSourcesAndHistoryAndIsPrivate() {
        tasks.create(owner,project,new CreateTaskRequest("Login page",null,null,null,null,null,null));
        var conversation=chat.create(viewer,project);
        fake.callTool("search_tasks","{\"query\":\"Login\"}",10,5);
        fake.reply("CHA-1 is the login page.",20,5);
        var turn=chat.ask(viewer,project,conversation.id(),"Where is the login task?");
        assertEquals("Where is the login task?",turn.conversation().title());
        assertEquals("CHA-1 Login page",turn.assistantMessage().sources().get(0).label());
        assertEquals("search_tasks",turn.assistantMessage().steps().get(0).tool());
        assertEquals(2,chat.messages(viewer,project,conversation.id(),0,50).totalElements());
        assertThrows(ResourceNotFoundException.class,()->chat.messages(owner,project,conversation.id(),0,50));
        assertThrows(ResourceNotFoundException.class,()->chat.create(admin,project));
        chat.rename(viewer,project,conversation.id(),"My renamed chat");
        fake.reply("It is in the project.",5,5);
        chat.ask(viewer,project,conversation.id(),"Where is it?");
        assertTrue(fake.prompts().get(fake.prompts().size()-1).getInstructions().stream()
                .anyMatch(m->m.getText().equals("CHA-1 is the login page.")));
        assertEquals("My renamed chat",chat.list(viewer,project,0,20).content().get(0).title());
        chat.delete(viewer,project,conversation.id());
        assertEquals(0,chat.list(viewer,project,0,20).totalElements());
        assertEquals(0,db.queryForObject("select count(*) from ai_messages where conversation_id=?",Long.class,conversation.id()));
    }

    @Test
    void disabledAgentDoesNotSaveHalfTurnAndExpiredChatsAreGone() {
        var c=chat.create(viewer,project);
        db.update("update workspaces set ai_enabled=false where id=?",workspace.getId());
        var failure=assertThrows(AiException.class,()->chat.ask(viewer,project,c.id(),"What is overdue?"));
        assertEquals(ErrorCode.AI_DISABLED,failure.code());
        assertEquals(0,chat.messages(viewer,project,c.id(),0,50).totalElements());
        assertNull(chat.list(viewer,project,0,20).content().get(0).lastMessageAt());
        assertThrows(BadRequestException.class,()->chat.ask(viewer,project,c.id(),"x".repeat(2001)));
        db.update("update ai_conversations set created_at=now()-interval '31 days' where id=?",c.id());
        assertThrows(ResourceNotFoundException.class,()->chat.messages(viewer,project,c.id(),0,50));
        chat.cleanup();
        assertEquals(0,db.queryForObject("select count(*) from ai_conversations where id=?",Long.class,c.id()));
    }

    @Test
    void sharedBasicSummaryCooldownSurvivesAnotherAuthorAndMembershipRemoval() {
        db.update("update workspaces set ai_enabled=false where id=?",workspace.getId());
        tasks.create(owner,project,new CreateTaskRequest("Login page",null,null,null,null,null,null));
        assertNull(summaries.latest(viewer,project,Kind.PROJECT,null).summary());
        var basic=summaries.generate(owner,project,Kind.PROJECT,null);
        assertEquals(Mode.BASIC,basic.mode());
        assertTrue(basic.keyNumbers().stream().anyMatch(n->n.key().equals("totalTasks") && n.value()==1));
        assertEquals(basic.id(),summaries.latest(viewer,project,Kind.PROJECT,null).summary().id());
        var other=summaries.generate(viewer,project,Kind.PROJECT,null);
        assertEquals(basic.keyNumbers(),other.keyNumbers());
        assertEquals(basic.sources(),other.sources());
        assertEquals(ErrorCode.AI_SUMMARY_COOLDOWN,assertThrows(AiException.class,
                ()->summaries.generate(owner,project,Kind.PROJECT,null)).code());
        assertThrows(ResourceNotFoundException.class,()->summaries.latest(admin,project,Kind.PROJECT,null));
        assertTrue(fake.prompts().isEmpty());
        var c=chat.create(viewer,project);
        db.update("delete from project_members where project_id=? and user_id=?",project,viewer.getId());
        assertEquals(0,db.queryForObject("select count(*) from ai_conversations where id=?",Long.class,c.id()));
        assertEquals(other.id(),summaries.latest(owner,project,Kind.PROJECT,null).summary().id());
    }

    @Test
    void weeklyUsesPriorBaselineAndSeparatelyThrottlesKind() {
        db.update("update workspaces set ai_enabled=false where id=?",workspace.getId());
        var first=summaries.generate(owner,project,Kind.WEEKLY,null);
        assertNull(first.riskComparisonAt());
        assertFalse(first.keyNumbers().stream().anyMatch(n->n.key().equals("newRisks")));
        db.update("update ai_summary_generation set last_success_at=now()-interval '11 minutes' where project_id=?",project);
        var next=summaries.generate(owner,project,Kind.WEEKLY,null);
        assertEquals(first.generatedAt().getEpochSecond(),
                next.riskComparisonAt().getEpochSecond());
        assertTrue(next.keyNumbers().stream().anyMatch(n->n.key().equals("newRisks") && n.value()==0));
        assertDoesNotThrow(()->summaries.generate(owner,project,Kind.PROJECT,null));
    }

    @Test
    void permissionReductionRedactsHistoryAndDoesNotReplayIt() {
        db.update("""
                update project_member_roles set role='MEMBER' where project_member_id in
                (select id from project_members where project_id=? and user_id=?)
                """,project,viewer.getId());
        var c=chat.create(viewer,project);
        fake.reply("Old answer visible to a member.",5,5);
        chat.ask(viewer,project,c.id(),"My private question.");
        db.update("""
                update project_member_roles set role='VIEWER' where project_member_id in
                (select id from project_members where project_id=? and user_id=?)
                """,project,viewer.getId());
        var rows=chat.messages(viewer,project,c.id(),0,50).content();
        assertTrue(rows.stream().allMatch(m->m.text().contains("no longer available")));
        fake.clear();
        fake.reply("A new answer.",5,5);
        chat.ask(viewer,project,c.id(),"New question.");
        assertTrue(fake.prompts().get(0).getInstructions().stream()
                .noneMatch(m->m.getText().contains("Old answer visible")));
    }

    @Test
    void oldMessagesStayReadableAfterGettingMorePermissions() {
        String change="""
                update project_member_roles set role=? where project_member_id in
                (select id from project_members where project_id=? and user_id=?)
                """;
        db.update(change,"MEMBER",project,viewer.getId());
        var c=chat.create(viewer,project);
        fake.reply("An answer for a member.",5,5);
        chat.ask(viewer,project,c.id(),"My question.");
        db.update(change,"PROJECT_MANAGER",project,viewer.getId());
        assertEquals(List.of("An answer for a member.","My question."),
                chat.messages(viewer,project,c.id(),0,50).content().stream().map(m->m.text()).toList());
    }

    @Test
    void anAppliedProposalShowsItsResultAndTheModelIsTold() {
        var c=chat.create(owner,project);
        var pending=propose(c.id(),"Login crash");
        assertEquals(ProposalStatus.PENDING,pending.status());
        proposals.apply(owner,project,pending.id(),new ApplyProposalRequest(null,null,null));

        var card=chat.messages(owner,project,c.id(),0,50).content().get(0).proposals().get(0);
        assertEquals(ProposalStatus.APPLIED,card.status());
        assertEquals("CHA-1 Login crash",card.results().get(0).source().label());
        fake.reply("Yes.",5,5);
        chat.ask(owner,project,c.id(),"Is it there now?");
        assertTrue(fake.prompts().get(fake.prompts().size()-1).getInstructions().stream()
                .anyMatch(m->m instanceof SystemMessage
                        && m.getText().contains("Create Login crash: APPLIED (CHA-1 Login crash)")));
    }

    @Test
    void deletingAConversationExpiresOnlyItsPendingProposals() {
        var c=chat.create(owner,project);
        var applied=propose(c.id(),"Login crash");
        proposals.apply(owner,project,applied.id(),new ApplyProposalRequest(null,null,null));
        var pending=propose(c.id(),"Logout crash");
        chat.delete(owner,project,c.id());
        assertEquals(ProposalStatus.APPLIED,proposals.get(owner,project,applied.id()).status());
        assertEquals(ProposalStatus.EXPIRED,proposals.get(owner,project,pending.id()).status());
    }

    @Test
    void anEndedSprintsSummaryLeavesOutWhatIsNotKnown() {
        db.update("update workspaces set ai_enabled=false where id=?",workspace.getId());
        db.update("""
                update project_member_roles set role='SCRUM_MASTER' where project_member_id in
                (select id from project_members where project_id=? and user_id=?)
                """,project,viewer.getId());
        LocalDate today=LocalDate.now();
        long sprint=sprints.create(viewer,project,new SprintRequest("Sprint 1","Ship it",null,today,today.plusDays(13))).id();
        long task=tasks.create(owner,project,new CreateTaskRequest("Login page",null,null,null,null,null,null)).id();
        sprints.move(viewer,project,new MoveSprintTaskRequest(task,sprint,null));
        sprints.start(viewer,sprint,null);
        sprints.cancel(owner,sprint,new CancelSprintRequest("Obsolete"));
        String text=summaries.generate(owner,project,Kind.SPRINT,sprint).text();
        assertFalse(text.contains("null"),text);
    }

    @Test
    void successfulModelSummaryIsSharedAndRecordsUsage() {
        String answer=("The project is at an early stage. Review the progress report before making changes. ").repeat(9).strip();
        fake.reply(answer,12,34);
        var summary=summaries.generate(viewer,project,Kind.PROJECT,null);
        assertEquals(Mode.AI,summary.mode());
        assertEquals(answer,summary.text());
        assertEquals(summary.id(),summaries.latest(owner,project,Kind.PROJECT,null).summary().id());
        assertEquals(1,fake.prompts().size());
        assertEquals(46L,db.queryForObject("""
                select coalesce(sum(prompt_tokens+completion_tokens),0) from ai_usage where workspace_id=?
                """,Long.class,workspace.getId()));
    }

    /** The owner asks for a new task; returns the card of the answer. */
    private ProposalResponse propose(UUID conversation,String title) {
        fake.callTool("create_tasks","{\"tasks\":[{\"title\":\""+title+"\"}]}",5,5);
        fake.reply("It is ready to review.",5,5);
        return chat.ask(owner,project,conversation,"Create a task").assistantMessage().proposals().get(0);
    }
    private User person(String name) {
        return users.save(User.builder().firstName(name).lastName("Chat")
                .email(name+"-"+UUID.randomUUID()+"@example.com").enabled(true).build());
    }
    private void join(User user,Role role) {
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user).role(role).build());
    }
}
