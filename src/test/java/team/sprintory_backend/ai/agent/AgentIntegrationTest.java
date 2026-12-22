package team.sprintory_backend.ai.agent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.ai.agent.dto.AgentAnswer;
import team.sprintory_backend.ai.agent.dto.AgentAnswer.StopReason;
import team.sprintory_backend.ai.agent.dto.UpdateAssistantSettingsRequest;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.models.AiProposal;
import team.sprintory_backend.ai.agent.models.AiUsage;
import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.repositories.AiProposalRepository;
import team.sprintory_backend.ai.agent.repositories.AiUsageRepository;
import team.sprintory_backend.ai.agent.services.AgentService;
import team.sprintory_backend.ai.agent.services.AssistantSettingsService;
import team.sprintory_backend.ai.agent.services.FakeChatModel;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.AiToolRegistry;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.agent.tools.read.GetProjectContextTool;
import team.sprintory_backend.dependency.dto.DependencyCreateRequest;
import team.sprintory_backend.dependency.services.DependencyService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.ai.dto.PriorityOrderResponse;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.ai.services.PriorityOrderService;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;
import team.sprintory_backend.workspace.services.WorkspaceService;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The agent end to end with the scripted FakeChatModel (docs/ai-docs.md §11). Not @Transactional: the answer
 * runs on applicationTaskExecutor and must see committed data, so each test deletes its workspaces after.
 */
@TestPropertySource(properties = "spring.ai.model.chat=fake")
@Import(AgentIntegrationTest.TestTools.class)
class AgentIntegrationTest extends AbstractIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class TestTools {
        /** Takes longer than the short deadline of {@link #deadlineStopsFurtherModelCalls}. */
        @Bean AiTool<NoInput> slowTool() {
            return tool("slow_tool", ToolKind.READ, ProjectPermission.VIEW_WORK, (context, run) -> {
                try {
                    Thread.sleep(800);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return ToolResult.ok(java.util.Map.of(), List.of());
            });
        }

        /** A WRITE tool without a real action: stores a PENDING proposal and changes nothing else. */
        @Bean AiTool<NoInput> testWriteTool(AiProposalRepository proposals) {
            return tool("test_write", ToolKind.WRITE, ProjectPermission.EDIT_TASKS, (context, run) -> {
                AiProposal proposal = proposals.save(proposal(context.projectId(), context.user().getId()));
                context.run().addProposal(proposal.getId());
                return ToolResult.ok(java.util.Map.of("proposalId", proposal.getId()), List.of());
            });
        }

        private static AiTool<NoInput> tool(String name, ToolKind kind, ProjectPermission permission,
                                            java.util.function.BiFunction<AiToolContext, NoInput, ToolResult> body) {
            return new AiTool<>() {
                public String name() { return name; }
                public String label() { return name; }
                public String description() { return "Test tool."; }
                public ToolKind kind() { return kind; }
                public ProjectPermission requiredPermission() { return permission; }
                public Class<NoInput> inputType() { return NoInput.class; }
                public ToolResult execute(AiToolContext context, NoInput input) { return body.apply(context, input); }
            };
        }
    }

    @Autowired AgentService agent;
    @Autowired AssistantSettingsService settings;
    @Autowired FakeChatModel fake;
    @Autowired AiToolRegistry registry;
    @Autowired AiUsageRepository usage;
    @Autowired AiProposalRepository proposals;
    @Autowired ProjectAccess projectAccess;
    @Autowired GetProjectContextTool projectContext;
    @Autowired ObjectMapper mapper;
    @Autowired ObjectProvider<ChatClient.Builder> chatClients;
    @Autowired @Qualifier("applicationTaskExecutor") Executor executor;
    @Autowired UserRepository users;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired ProjectRepository projects;
    @Autowired ProjectMemberRepository projectMembers;
    @Autowired ProjectService projectService;
    @Autowired WorkspaceService workspaceService;
    @Autowired TaskApiService tasks;
    @Autowired InsightService insights;
    @Autowired PriorityOrderService priorityOrders;
    @Autowired DependencyService dependencies;
    @Autowired JdbcTemplate jdbc;

    private final List<Long> createdWorkspaces = new ArrayList<>();
    private User owner, viewer, outsider;
    private Workspace workspace;
    private long projectId;

    @BeforeEach
    void setup() {
        fake.clear();
        owner = person("owner");
        viewer = person("viewer");
        outsider = person("outsider");
        workspace = workspace();
        join(owner, Role.WORKSPACE_ADMIN);
        join(viewer, Role.WORKSPACE_MEMBER);
        join(outsider, Role.WORKSPACE_ADMIN);
        projectId = project("AGT");
        addToProject(viewer, ProjectRole.VIEWER);
    }

    @AfterEach
    void cleanup() {
        fake.clear();
        createdWorkspaces.forEach(id -> jdbc.update("delete from workspaces where id = ?", id));
    }

    @Test
    void toolRunsAsTheUserAndItsResultGoesBackToTheModel() {
        tasks.create(owner, projectId, new CreateTaskRequest("Login page", null, null, null, null, null, null));
        fake.callTool("search_tasks", "{\"query\":\"Login\"}", 100, 10);
        fake.reply("AGT-1 is the login page.", 150, 20);

        AgentAnswer answer = agent.answer(viewer, projectId, List.of(), "Where is the login task?");

        assertEquals(StopReason.COMPLETED, answer.stopReason());
        assertEquals("AGT-1 is the login page.", answer.text());
        assertEquals(List.of(new team.sprintory_backend.ai.agent.tools.AgentRun.Step(
                "search_tasks", "Searched tasks", ToolResult.Status.OK)), answer.steps());
        assertEquals("AGT-1 Login page", answer.sources().get(0).label());
        assertTrue(toolResults(fake.prompts().get(1)).contains("Login page"));
        assertTrue(fake.prompts().get(0).getInstructions().get(0).getText().contains("\"key\":\"AGT\""),
                "the project context is in the system message");
        // One usage row per model call: counts and the model, never any text (the table has no text column).
        List<AiUsage> rows = usage.findAll().stream().filter(r -> r.getWorkspaceId().equals(workspace.getId())).toList();
        assertEquals(2, rows.size());
        assertEquals(280, rows.stream().mapToInt(r -> r.getPromptTokens() + r.getCompletionTokens()).sum());
        assertTrue(rows.stream().allMatch(r -> "fake".equals(r.getModel()) && r.getUserId().equals(viewer.getId())));
    }

    @Test
    void whatToWorkOnNextUsesTheAiOrderAndThePageReusesIt() {
        long someday = tasks.create(owner, projectId,
                new CreateTaskRequest("Someday", null, null, null, null, null, null)).id();
        long crash = tasks.create(owner, projectId, new CreateTaskRequest("Crash", TaskType.BUG, null, null, null,
                null, null, LocalDate.now(), LocalDate.now())).id();
        fake.callTool("get_suggested_priorities", "{}", 1, 1);
        // The order call (the score order is AGT-2, AGT-1): the model puts AGT-1 first and assumes a link.
        fake.reply("{\"order\":[{\"taskId\":" + someday + ",\"reason\":\"The crash fix needs it.\"},"
                + "{\"taskId\":" + crash + ",\"reason\":\"Then the crash.\",\"assumedBlocker\":\"AGT-1\"}]}", 1, 1);
        fake.reply("Start with AGT-1.", 1, 1);

        AgentAnswer answer = agent.answer(viewer, projectId, List.of(), "What should we work on next?");

        String results = toolResults(fake.prompts().get(2));
        assertTrue(results.contains("\"orderedBy\":\"AI\"") && results.contains("The crash fix needs it."), results);
        assertEquals(List.of("AGT-1 Someday", "AGT-2 Crash"),
                answer.sources().stream().map(source -> source.label()).toList());

        int calls = fake.prompts().size();
        var page = priorityOrders.order(viewer, projectId, false);
        assertEquals(calls, fake.prompts().size(), "unchanged facts reuse the stored order");
        assertEquals(PriorityOrderResponse.Source.AI, page.source());
        assertEquals(List.of("AGT-1", "AGT-2"), page.rows().stream().map(PriorityOrderResponse.Row::key).toList());
        assertEquals(List.of(2, 1), page.rows().stream().map(PriorityOrderResponse.Row::scorePosition).toList());
        assertEquals("AGT-1", page.rows().get(1).assumedBlocker().key());
    }

    /**
     * Every model call of an answer sends all of the caller's tool definitions; a Project Manager gets the most.
     * Measured offline (characters / 4 is a rough token count) to decide on grouping the tools.
     */
    @Test
    void toolDefinitionsOfAProjectManagerStayWithinTheirBudget() {
        var callbacks = registry.callbacksFor(projectAccess.requireMember(projectId, owner, ProjectPermission.VIEW_WORK));
        int chars = callbacks.stream().mapToInt(c -> c.getToolDefinition().name().length()
                + c.getToolDefinition().description().length() + c.getToolDefinition().inputSchema().length()).sum();

        System.out.println("Tool definitions of a Project Manager: " + callbacks.size() + " tools, " + chars
                + " characters, about " + chars / 4 + " tokens per model call");
        // Measured 22 Dec 2026: 61 tools, 47,033 characters (about 11,800 tokens). Grouping tools waits until this grows.
        assertTrue(chars < 60_000, chars + " characters");
    }

    @Test
    void anInvalidOrderFallsBackToTheScoreOrder() {
        tasks.create(owner, projectId, new CreateTaskRequest("Someday", null, null, null, null, null, null));
        tasks.create(owner, projectId, new CreateTaskRequest("Crash", TaskType.BUG, null, null, null, null, null,
                LocalDate.now(), LocalDate.now()));
        fake.reply("{\"order\":[]}", 1, 1);

        var page = priorityOrders.order(viewer, projectId, false);

        assertEquals(PriorityOrderResponse.Source.SCORE, page.source());
        assertEquals(PriorityOrderResponse.Fallback.FAILED, page.fallback());
        assertEquals(List.of("AGT-2", "AGT-1"), page.rows().stream().map(PriorityOrderResponse.Row::key).toList());
        assertEquals(1, usage.findAll().stream().filter(r -> r.getProjectId().equals(projectId)).count(),
                "a refused reply still spent its tokens");
    }

    @Test
    void insightsReachTheModelInShortFormWithOneSourceEach() {
        long blocked = tasks.create(owner, projectId,
                new CreateTaskRequest("Someday", null, null, null, null, null, null)).id();
        long crash = tasks.create(owner, projectId, new CreateTaskRequest("Crash", TaskType.BUG, TaskPriority.LOW,
                null, null, null, null, LocalDate.now(), LocalDate.now())).id();
        dependencies.add(owner, crash, new DependencyCreateRequest(crash, blocked));
        fake.callTool("list_insights", "{}", 1, 1);
        fake.reply("Raise AGT-2.", 1, 1);

        AgentAnswer answer = agent.answer(owner, projectId, List.of(), "Any problems?");

        String results = toolResults(fake.prompts().get(1));
        for (String kept : List.of("\"title\":\"Raise AGT-2 to Medium\"", "\"score\":42", "\"factor\":\"Due date\"",
                "\"Set priority to Medium\"")) {
            assertTrue(results.contains(kept), results);
        }
        for (String dropped : List.of("\"key\"", "\"dismissed\"", "\"ruleVersion\"", "\"weight\"", "\"parameters\"",
                "\"requiredPermission\"", "\"Milestone\"")) {
            assertFalse(results.contains(dropped), results);
        }
        assertEquals(List.of("AGT-2 Crash"), answer.sources().stream().map(source -> source.label()).toList(),
                "the task itself, not the one it blocks");
    }

    @Test
    void risksToolReturnsTheSameScoreInCompactFormWithSubjectCitation() {
        var due = LocalDate.now().minusDays(20);
        long taskId = tasks.create(owner, projectId, new CreateTaskRequest("Overdue", TaskType.BUG,
                TaskPriority.MEDIUM, owner.getId(), null, null, null, due.minusDays(1), due)).id();
        var risk = insights.list(viewer, projectId,
                team.sprintory_backend.ai.models.InsightType.DELAY_RISK, false).insights().get(0);
        fake.callTool("risks_and_bottlenecks", "{}", 1, 1);
        fake.reply("AGT-1 is overdue.", 1, 1);
        AgentAnswer answer = agent.answer(viewer, projectId, List.of(), "What is at risk?");
        String results = toolResults(fake.prompts().get(1));
        assertTrue(results.contains("\"score\":" + risk.score()), results);
        assertTrue(results.contains("Overdue minimum warning adjustment"), results);
        assertFalse(results.contains("\"ruleVersion\""), results);
        assertFalse(results.contains("\"weight\""), results);
        assertFalse(results.contains("\"parameters\""), results);
        assertEquals(List.of(taskId), answer.sources().stream().map(source -> source.id()).toList());
    }

    @Test
    void inputIsReadStrictlyAndInvalidInputGoesBackToTheModel() {
        fake.callTool("get_task", "{\"unknown\":1}", 1, 1);
        fake.callTool("get_progress_report", "{\"from\":\"2026-12-01\",\"to\":\"2026-12-18\"}", 1, 1);
        fake.callTool("list_insights", "{\"type\":\"PRIORITY\"}", 1, 1);
        fake.reply("Sorry, which task?", 1, 1);

        AgentAnswer answer = agent.answer(viewer, projectId, List.of(), "Read the task");

        assertEquals(StopReason.COMPLETED, answer.stopReason());
        assertEquals(List.of(ToolResult.Status.ERROR, ToolResult.Status.OK, ToolResult.Status.OK),
                answer.steps().stream().map(step -> step.status()).toList(), "dates and enums are read");
        assertTrue(toolResults(fake.prompts().get(1)).contains("INVALID_INPUT"));
    }

    @Test
    void idsOfAnotherProjectAreNotFound() {
        long otherProject = project("OTH");
        long otherTask = tasks.create(owner, otherProject,
                new CreateTaskRequest("Secret task", null, null, null, null, null, null)).id();
        fake.callTool("get_task", "{\"task\":\"" + otherTask + "\"}", 1, 1);
        fake.callTool("get_task_dependencies", "{\"task\":\"" + otherTask + "\"}", 1, 1);
        fake.reply("Not found.", 1, 1);

        AgentAnswer answer = agent.answer(owner, projectId, List.of(), "Read task " + otherTask);

        assertTrue(answer.steps().stream().allMatch(step -> step.status() == ToolResult.Status.ERROR));
        String results = toolResults(fake.prompts().get(1)) + toolResults(fake.prompts().get(2));
        assertTrue(results.contains("NOT_FOUND"));
        assertFalse(results.contains("Secret task"));
    }

    @Test
    void theNinthToolCallStopsTheAnswer() {
        for (int i = 0; i < 9; i++) fake.callTool("list_members", "{}", 1, 1);
        fake.reply("never reached", 1, 1);

        AgentAnswer answer = agent.answer(viewer, projectId, List.of(), "Who is here?");

        assertEquals(StopReason.TOOL_LIMIT, answer.stopReason());
        assertEquals(8, answer.steps().size());
        assertTrue(answer.text().startsWith("I stopped after 8 tool calls. Here is what I found so far:"));
    }

    @Test
    void deadlineStopsFurtherModelCalls() throws InterruptedException {
        // The bean's 50 s cannot be waited for: the same service with a 300 ms limit.
        AgentService quick = new AgentService(projectAccess, registry, projectContext, mapper, settings, usage,
                chatClients, executor, Duration.ofMillis(300), 8, 30);
        fake.callTool("slow_tool", "{}", 1, 1);
        fake.reply("too late", 1, 1);

        AgentAnswer answer = quick.answer(viewer, projectId, List.of(), "Slow question");

        assertEquals(StopReason.TIME_LIMIT, answer.stopReason());
        assertTrue(answer.text().startsWith("I ran out of time."));
        Thread.sleep(1500); // let the worker finish its tool; the advisor then refuses the next model call
        assertEquals(1, fake.prompts().size());
    }

    @Test
    void writeToolsOnlyStorePendingProposalsAndOnlyWhereAllowed() {
        fake.callTool("test_write", "{}", 1, 1);
        fake.reply("Proposed.", 1, 1);

        AgentAnswer answer = agent.answer(owner, projectId, List.of(), "Change something");

        assertEquals(1, answer.proposalIds().size());
        AiProposal stored = proposals.findById(answer.proposalIds().get(0)).orElseThrow();
        assertEquals(ProposalStatus.PENDING, stored.getStatus());
        assertEquals(owner.getId(), stored.getUserId());

        assertTrue(toolNames(owner).contains("test_write"));
        Set<String> viewerTools = toolNames(viewer);
        assertTrue(viewerTools.contains("search_tasks"));
        assertFalse(viewerTools.contains("test_write"), "no EDIT_TASKS");
        assertFalse(viewerTools.contains("get_workload"), "Viewers have no ALLOCATION_VIEW_OWN");
        var project = projects.findById(projectId).orElseThrow();
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        project.setClosedAt(Instant.now());
        projects.save(project);
        Set<String> closed = toolNames(owner);
        assertTrue(closed.contains("search_tasks"));
        assertFalse(closed.contains("test_write"), "a closed project gets no ordinary write tools");
        assertTrue(closed.contains("reopen_project"), "the authorized lifecycle exception is available");
    }

    @Test
    void refusalsComeInTheDocumentedOrder() {
        assertThrows(ResourceNotFoundException.class, () -> ask(outsider), "workspace admin outside the project");

        workspace.setAiEnabled(false);
        workspaces.save(workspace);
        assertEquals(ErrorCode.AI_DISABLED, refusal(() -> ask(viewer)).code());
        workspace.setAiEnabled(true);
        workspace.setAiMonthlyTokenLimit(100L);
        workspaces.save(workspace);

        usage.save(new AiUsage(null, workspace.getId(), projectId, owner.getId(), "fake", 90, 10, Instant.now()));
        assertEquals(ErrorCode.AI_BUDGET_EXCEEDED, refusal(() -> ask(viewer)).code());
        workspace.setAiMonthlyTokenLimit(null);
        workspaces.save(workspace);

        for (int i = 0; i < 30; i++) ask(viewer);
        AiException limited = refusal(() -> ask(viewer));
        assertEquals(ErrorCode.AI_RATE_LIMIT, limited.code());
        assertEquals(429, limited.status());
    }

    @Test
    void theServerBudgetCountsEveryWorkspace() {
        Workspace other = workspace();
        usage.save(new AiUsage(null, other.getId(), 1L, owner.getId(), "fake", 5_000_000, 0, Instant.now()));
        assertEquals(ErrorCode.AI_BUDGET_EXCEEDED, refusal(() -> ask(viewer)).code());
        assertTrue(settings.get(owner, workspace.getId()).serverLimitReached());
    }

    @Test
    void settingsAreForAdminsAndAuditedOnlyWhenChanged() {
        assertThrows(AccessDeniedException.class, () -> settings.get(viewer, workspace.getId()));
        assertThrows(BadRequestException.class, () -> settings.update(owner, workspace.getId(),
                new UpdateAssistantSettingsRequest(true, 1_000_001L)));

        settings.update(owner, workspace.getId(), new UpdateAssistantSettingsRequest(true, null));
        assertEquals(0, auditEntries(), "same values");
        var changed = settings.update(owner, workspace.getId(), new UpdateAssistantSettingsRequest(false, 400_000L));
        assertEquals(1, auditEntries());
        assertFalse(changed.enabled());
        assertEquals(400_000L, changed.effectiveLimit());

        usage.save(new AiUsage(null, workspace.getId(), projectId, viewer.getId(), "fake", 30, 5, Instant.now()));
        usage.save(new AiUsage(null, workspace.getId(), 999_999_999L, 999_999_999L, "fake", 100, 0, Instant.now()));
        var report = settings.usage(owner, workspace.getId());
        assertEquals(135, report.totalTokens());
        assertEquals("Deleted project", report.byProject().get(0).projectName());
        assertEquals("AGT project", report.byProject().get(1).projectName());
        assertEquals("Deleted user", report.byUser().get(0).name());
        assertEquals("viewer AI Agent", report.byUser().get(1).name());
    }

    @Test
    void leavingDeletesTheProposals() {
        User second = person("second");
        join(second, Role.WORKSPACE_MEMBER);
        addToProject(second, ProjectRole.MEMBER);
        proposals.save(proposal(projectId, viewer.getId()));
        proposals.save(proposal(projectId, second.getId()));

        projectService.removeMember(owner, projectId, viewer.getId());
        workspaceService.removeMember(owner, workspace.getId(), second.getId());

        assertTrue(proposals.findAll().stream().noneMatch(p -> p.getProjectId().equals(projectId)));
    }

    private AgentAnswer ask(User user) {
        return agent.answer(user, projectId, List.of(), "Hello");
    }

    private static AiException refusal(Supplier<?> call) {
        return assertThrows(AiException.class, call::get);
    }

    private Set<String> toolNames(User user) {
        Set<String> names = new HashSet<>();
        registry.callbacksFor(projectAccess.requireMember(projectId, user, ProjectPermission.VIEW_WORK))
                .forEach(callback -> names.add(callback.getToolDefinition().name()));
        return names;
    }

    private static String toolResults(Prompt prompt) {
        StringBuilder text = new StringBuilder();
        prompt.getInstructions().stream().filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .forEach(message -> message.getResponses().forEach(r -> text.append(r.responseData())));
        return text.toString();
    }

    private Integer auditEntries() {
        return jdbc.queryForObject("select count(*) from audit_log_entries where workspace_id = ? and action = ?",
                Integer.class, workspace.getId(), "AI_SETTINGS_UPDATED");
    }

    private static AiProposal proposal(Long projectId, Long userId) {
        Instant now = Instant.now();
        return AiProposal.builder().projectId(projectId).userId(userId).status(ProposalStatus.PENDING)
                .actionType("TEST").parameters("{}").preview("{}").expectedValues("{}").destructive(false)
                .confirmations("[]").sources("[]").createdAt(now).expiresAt(now.plus(Duration.ofDays(7))).build();
    }

    private User person(String name) {
        return users.save(User.builder().firstName(name).lastName("AI Agent")
                .email(name + "-" + UUID.randomUUID() + "@example.com").enabled(true).build());
    }

    private Workspace workspace() {
        Workspace created = workspaces.save(Workspace.builder().name("Agent fixture")
                .slug("agent-" + UUID.randomUUID()).build());
        createdWorkspaces.add(created.getId());
        return created;
    }

    private long project(String key) {
        return projectService.create(owner, workspace.getId(),
                new CreateProjectRequest(key + " project", key, ProjectTemplate.SCRUM, null)).id();
    }

    private void join(User user, Role role) {
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user).role(role).build());
    }

    private void addToProject(User user, ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projects.getReferenceById(projectId)).user(user)
                .roles(new HashSet<>(Set.of(role))).build());
    }
}
