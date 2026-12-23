package team.sprintory_backend.ai.agent.proposals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;
import team.sprintory_backend.AbstractIntegrationTest;
import team.sprintory_backend.ai.agent.proposals.management.AddMemberAction;
import team.sprintory_backend.ai.agent.proposals.management.DeleteTaskAction;
import team.sprintory_backend.ai.agent.proposals.management.LinkMilestoneAction;
import team.sprintory_backend.milestone.dto.TaskMilestoneRequest;
import team.sprintory_backend.ai.agent.dto.ApplyProposalRequest;
import team.sprintory_backend.ai.agent.dto.CreateProposalRequest;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Change;
import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.services.AgentService;
import team.sprintory_backend.ai.agent.services.FakeChatModel;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.AiToolRegistry;
import team.sprintory_backend.dependency.dto.DependencyCreateRequest;
import team.sprintory_backend.dependency.exceptions.DependencyConflict;
import team.sprintory_backend.dependency.services.DependencyService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.dto.MilestoneRequest;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.CreateSubtaskRequest;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.services.SubtaskService;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.repositories.WorkspaceRepository;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Creating and applying proposals on real services and PostgreSQL (docs/ai-docs.md §15). Not @Transactional:
 * the dry run, the apply and the stored failure are transactions of their own, so the workspace is deleted after.
 */
@TestPropertySource(properties = "spring.ai.model.chat=fake")
class ProposalIntegrationTest extends AbstractIntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2027, 3, 1);
    private static final ApplyProposalRequest ALL = new ApplyProposalRequest(null, null, null);

    @Autowired ProposalService proposals;
    @Autowired InsightProposals insightProposals;
    @Autowired CreateTasksAction createTasks;
    @Autowired UpdateTasksAction updateTasks;
    @Autowired DeleteTaskAction deleteTask;
    @Autowired LinkMilestoneAction linkMilestone;
    @Autowired AddMemberAction addMember;
    @Autowired AgentService agent;
    @Autowired AiToolRegistry registry;
    @Autowired FakeChatModel fake;
    @Autowired TaskApiService tasks;
    @Autowired team.sprintory_backend.timelog.services.TimeEntryService timeEntries;
    @Autowired team.sprintory_backend.retro.services.RetroService retros;
    @Autowired SubtaskService subtasks;
    @Autowired DependencyService dependencies;
    @Autowired SprintService sprints;
    @Autowired MilestoneService milestones;
    @Autowired ProjectAccess projectAccess;
    @Autowired ProjectService projectService;
    @Autowired ProjectRepository projects;
    @Autowired ProjectMemberRepository projectMembers;
    @Autowired UserRepository users;
    @Autowired WorkspaceRepository workspaces;
    @Autowired WorkspaceMemberRepository workspaceMembers;
    @Autowired JdbcTemplate jdbc;

    private User owner, dev, viewer;
    private Workspace workspace;
    private long projectId;

    @BeforeEach
    void setup() {
        fake.clear();
        workspace = workspaces.save(Workspace.builder().name("Proposal fixture")
                .slug("proposal-" + UUID.randomUUID()).build());
        owner = person("owner", Role.WORKSPACE_ADMIN);
        dev = person("dev", Role.WORKSPACE_MEMBER);
        viewer = person("viewer", Role.WORKSPACE_MEMBER);
        projectId = project("PRP", ProjectTemplate.KANBAN);
        addToProject(projectId, dev, ProjectRole.MEMBER);
        addToProject(projectId, viewer, ProjectRole.VIEWER);
    }

    @AfterEach
    void cleanup() {
        fake.clear();
        jdbc.update("delete from workspaces where id = ?", workspace.getId());
    }

    @Test
    void nothingChangesUntilTheUserAppliesAndThenItIsMarked() {
        ProposalResponse proposal = ask("create_tasks", "{\"tasks\":[{\"title\":\"Login crash\",\"type\":\"BUG\","
                + "\"priority\":\"HIGH\",\"assigneeIds\":[" + dev.getId() + "]}]}");

        assertEquals(ProposalStatus.PENDING, proposal.status());
        assertEquals("Create Login crash", proposal.preview().summary());
        assertTrue(proposal.preview().items().get(0).changes()
                .contains(new Change("assignees", null, "dev Proposals")));
        // The dry run really created the task and rolled it back: no row, key number or notification is left.
        assertEquals(0, count("select count(*) from tasks where project_id = ?", projectId));
        assertEquals(0, count("select last_task_number from projects where id = ?", projectId));
        assertEquals(0, count("select count(*) from notifications where recipient_id = ?", dev.getId()));

        ProposalResponse applied = proposals.apply(owner, projectId, proposal.id(), ALL);

        assertEquals(ProposalStatus.APPLIED, applied.status());
        assertEquals("PRP-1 Login crash", applied.results().get(0).source().label());
        assertEquals(1, count("select count(*) from notifications where recipient_id = ? and type = 'TASK_ASSIGNED'",
                dev.getId()));
        task("By hand");
        assertEquals(List.of("PRP-1"), jdbc.queryForList("select distinct t.task_key from task_history h "
                + "join tasks t on t.id = h.task_id where t.project_id = ? and h.source = 'ASSISTANT'",
                String.class, projectId), "only the assistant's change is marked");
    }

    @Test
    void onlyTickedItemsAreAppliedAndOneBadItemChangesNothing() {
        ProposalResponse six = create(createTasks, newTask("A"), newTask("B"), newTask("C"), newTask("D"),
                newTask("E"), newTask("F"));
        assertThrows(BadRequestException.class, () -> proposals.apply(owner, projectId, six.id(), ticked(6)));
        ProposalResponse applied = proposals.apply(owner, projectId, six.id(), ticked(0, 2, 3, 5));
        assertEquals(List.of("A", "C", "D", "F"), titles());
        assertEquals(List.of(0, 2, 3, 5), applied.results().stream().map(ProposalResponse.Result::item).toList());

        ProposalResponse two = create(createTasks, newTask("G"), newTask("H", dev.getId()));
        projectService.removeMember(owner, projectId, dev.getId());
        ProposalResponse failed = proposals.apply(owner, projectId, two.id(), ALL);
        assertEquals(ProposalStatus.FAILED, failed.status());
        assertEquals("Item 2 (H): The assignee must be a member of this project.", failed.failureReason());
        assertEquals(List.of("A", "C", "D", "F"), titles(), "G was rolled back with H");
    }

    @Test
    void aProposalIsUsedOnceAndOnlyByItsOwner() {
        ProposalResponse proposal = create(createTasks, newTask("Once"));
        assertThrows(ResourceNotFoundException.class, () -> proposals.get(dev, projectId, proposal.id()));
        assertThrows(ResourceNotFoundException.class, () -> proposals.apply(dev, projectId, proposal.id(), ALL));

        var first = CompletableFuture.supplyAsync(() -> proposals.apply(owner, projectId, proposal.id(), ALL));
        var second = CompletableFuture.supplyAsync(() -> proposals.apply(owner, projectId, proposal.id(), ALL));
        assertEquals(ProposalStatus.APPLIED, first.join().status());
        assertEquals(first.join().results(), second.join().results(), "both clicks see the one result");
        assertEquals(List.of("Once"), titles());

        ProposalResponse cancelled = create(createTasks, newTask("Never"));
        proposals.cancel(owner, projectId, cancelled.id());
        assertEquals(ProposalStatus.CANCELLED, proposals.apply(owner, projectId, cancelled.id(), ALL).status());
        assertEquals(List.of("Once"), titles());
    }

    @Test
    void aProposalThatNoLongerFitsIsRefused() {
        long taskId = task("Task").id();

        ProposalResponse unrelated = create(updateTasks, priority(taskId, TaskPriority.HIGH));
        jdbc.update("update tasks set title = 'Renamed' where id = ?", taskId);
        assertEquals(ProposalStatus.APPLIED, proposals.apply(owner, projectId, unrelated.id(), ALL).status(),
                "another field changed");

        ProposalResponse stale = create(updateTasks, priority(taskId, TaskPriority.LOW));
        jdbc.update("update tasks set priority = 'HIGHEST' where id = ?", taskId);
        assertFailed(stale, "PRP-1 changed since this proposal. Ask the assistant again.");

        ProposalResponse expired = create(updateTasks, priority(taskId, TaskPriority.LOW));
        jdbc.update("update ai_proposals set expires_at = now() where id = ?", expired.id());
        assertEquals(ProposalStatus.EXPIRED, proposals.apply(owner, projectId, expired.id(), ALL).status());

        ProposalResponse demoted = proposals.create(context(dev), updateTasks,
                List.of(priority(taskId, TaskPriority.LOW)));
        jdbc.update("update project_member_roles set role = 'VIEWER' where project_member_id = "
                + "(select id from project_members where project_id = ? and user_id = ?)", projectId, dev.getId());
        ProposalResponse refused = proposals.apply(dev, projectId, demoted.id(), ALL);
        assertEquals("You no longer have permission.", refused.failureReason());

        ProposalResponse closed = create(updateTasks, priority(taskId, TaskPriority.LOW));
        jdbc.update("update projects set lifecycle_status = 'COMPLETED' where id = ?", projectId);
        assertFailed(closed, "Project is read-only.");
        jdbc.update("update projects set lifecycle_status = 'ACTIVE' where id = ?", projectId);

        ProposalResponse deleted = create(updateTasks, priority(taskId, TaskPriority.LOW));
        tasks.delete(owner, projectId, taskId);
        assertFailed(deleted, "PRP-1 changed since this proposal. Ask the assistant again.");
    }

    @Test
    void theSameTaskTwiceInOneProposalIsRefused() {
        long taskId = task("Task").id();
        var twice = assertThrows(BadRequestException.class, () -> create(updateTasks,
                priority(taskId, TaskPriority.HIGH), priority(taskId, TaskPriority.LOW)));
        assertEquals("PRP-1 is in this proposal twice. Put all its changes in one item.", twice.getMessage());
    }

    @Test
    void newSubtasksAndCommentsNeedTheirTaskButNotItsOldValues() {
        long taskId = task("Parent").id();
        String comment = "{\"task\":\"PRP-1\",\"body\":\"Hello\"}";
        ProposalResponse first = ask("add_comment", comment);
        ProposalResponse second = ask("add_comment", comment);
        ProposalResponse subtask = ask("create_subtasks", "{\"parent\":\"PRP-1\",\"subtasks\":[{\"title\":\"Design\"}]}");

        jdbc.update("update tasks set title = 'Renamed' where id = ?", taskId);
        apply(first);
        tasks.delete(owner, projectId, taskId);
        assertFailed(second, "PRP-1 changed since this proposal. Ask the assistant again.");
        assertFailed(subtask, "PRP-1 changed since this proposal. Ask the assistant again.");
    }

    @Test
    void warningsAreConfirmedOnTheCardAndWipLimitsOnlyWarn() {
        TaskResponse blocker = tasks.create(owner, projectId,
                new CreateTaskRequest("Blocker", null, null, null, null, null, null, DAY, DAY));
        TaskResponse blocked = task("Blocked");
        dependencies.add(owner, blocked.id(), new DependencyCreateRequest(blocker.id(), blocked.id()));
        subtasks.create(owner, projectId, blocked.id(), new CreateSubtaskRequest("Open", null, null, null));
        long inProgress = column("In Progress");
        jdbc.update("update project_board_columns set wip_limit = 1 where id = ?", inProgress);

        ProposalResponse start = create(updateTasks, new UpdateTasksAction.Item(blocked.id(), null, null, null,
                inProgress, null, null, null, null, null, DAY, DAY.plusDays(1), null, null, null));
        assertEquals(Set.of(ConfirmationType.BLOCKED_TASK, ConfirmationType.SCHEDULE_CONFLICT), confirmations(start));
        assertThrows(DependencyConflict.class, () -> proposals.apply(owner, projectId, start.id(),
                confirmed(ConfirmationType.SCHEDULE_CONFLICT)));
        assertEquals(ProposalStatus.PENDING, proposals.get(owner, projectId, start.id()).status());
        ProposalResponse started = proposals.apply(owner, projectId, start.id(),
                confirmed(ConfirmationType.SCHEDULE_CONFLICT, ConfirmationType.BLOCKED_TASK));
        assertEquals(ProposalStatus.APPLIED, started.status());
        assertNull(started.results().get(0).warning());

        ProposalResponse finish = create(updateTasks, status(blocked.id(), column("Done")));
        assertTrue(confirmations(finish).contains(ConfirmationType.OPEN_SUBTASKS));

        ProposalResponse second = create(updateTasks, status(task("Second").id(), inProgress));
        assertEquals(Set.of(), confirmations(second));
        assertNotNull(proposals.apply(owner, projectId, second.id(), ALL).results().get(0).warning(), "WIP limit");
    }

    @Test
    void aDestructiveProposalNeedsItsTypedText() {
        long taskId = task("Doomed").id();
        ProposalResponse proposal = create(deleteTask, new DeleteTaskAction.Item(taskId));
        assertTrue(proposal.destructive());

        assertThrows(BadRequestException.class, () -> proposals.apply(owner, projectId, proposal.id(),
                new ApplyProposalRequest(null, null, "PRP-2")));
        assertEquals(List.of("Doomed"), titles());

        proposals.apply(owner, projectId, proposal.id(), new ApplyProposalRequest(null, null, " prp-1 "));
        assertEquals(List.of(), titles());
        assertEquals(1, count("select count(*) from audit_log_entries where project_id = ? "
                + "and action = 'TASK_DELETED' and source = 'ASSISTANT'", projectId));
    }

    @Test
    void insightActionsBecomeProposals() {
        long taskId = task("Task").id();

        ProposalResponse set = insightAction("SET_PRIORITY", taskId, TaskPriority.LOW, null);
        assertEquals(List.of(new Change("priority", "MEDIUM", "LOW")), set.preview().items().get(0).changes());
        ProposalResponse raised = insightAction("RAISE_TASK_PRIORITY", taskId, null, null);
        assertEquals(List.of(new Change("priority", "MEDIUM", "HIGH")), raised.preview().items().get(0).changes());
        proposals.apply(owner, projectId, insightAction("REASSIGN_TASK", taskId, null, dev.getId()).id(), ALL);
        assertEquals(List.of(dev.getId()), tasks.get(owner, projectId, taskId).assigneeIds());

        proposals.apply(owner, projectId, create(updateTasks, new UpdateTasksAction.Item(taskId, null, null,
                TaskPriority.HIGHEST, null, null, List.of(owner.getId(), dev.getId()), null, null, null, null, null,
                null, null, null)).id(), ALL);
        assertThrows(BadRequestException.class, () -> insightAction("RAISE_TASK_PRIORITY", taskId, null, null));
        assertThrows(BadRequestException.class, () -> insightAction("REASSIGN_TASK", taskId, null, dev.getId()),
                "several assignees");
        assertThrows(BadRequestException.class, () -> insightAction("SPLIT_TASK", taskId, null, null));
        assertThrows(AccessDeniedException.class, () -> insightProposals.create(viewer, projectId,
                new CreateProposalRequest("SET_PRIORITY",
                        new CreateProposalRequest.Parameters(taskId, TaskPriority.LOW, null))));
    }

    @Test
    void theModelCanPrepareSubtasksEditsAndComments() {
        task("Parent");
        apply(ask("create_subtasks", "{\"parent\":\"PRP-1\",\"subtasks\":[{\"title\":\"Design\"},"
                + "{\"title\":\"Build\",\"estimateMinutes\":90}]}"));
        apply(ask("update_tasks", "{\"tasks\":[{\"task\":\"PRP-3\",\"title\":\"Build it\",\"clear\":[\"ESTIMATE\"]}]}"));
        assertEquals(List.of("Parent", "Design", "Build it"), titles());
        assertEquals(1, count("select count(*) from tasks where project_id = ? and title = 'Build it' "
                + "and parent_task_id is not null and estimate_minutes is null", projectId));

        apply(ask("add_comment", "{\"task\":\"PRP-1\",\"body\":\"Please check @[" + dev.getId() + "]\"}"));
        assertEquals(1, count("select count(*) from notifications where recipient_id = ? and type = 'MENTIONED'",
                dev.getId()));

        Set<String> viewerTools = new HashSet<>();
        registry.callbacksFor(projectAccess.requireMember(projectId, viewer, ProjectPermission.VIEW_WORK))
                .forEach(callback -> viewerTools.add(callback.getToolDefinition().name()));
        assertTrue(viewerTools.contains("get_task"));
        for (String tool : List.of("create_tasks", "update_tasks", "create_subtasks", "add_comment")) {
            assertFalse(viewerTools.contains(tool), tool);
        }
    }

    @Test
    void newTasksGoIntoTheSprintInOrderAndIntoTheMilestone() {
        long scrum = project("SCR", ProjectTemplate.SCRUM);
        addToProject(scrum, dev, ProjectRole.SCRUM_MASTER);
        long sprintId = sprints.create(dev, scrum,
                new SprintRequest("Sprint 1", null, null, DAY, DAY.plusDays(13))).id();
        long milestoneId = milestones.create(owner, scrum, new MilestoneRequest("Beta", DAY, null)).id();
        AiToolContext context = new AiToolContext(dev,
                projectAccess.requireMember(scrum, dev, ProjectPermission.VIEW_WORK), new AgentRun());

        ProposalResponse batch = proposals.create(context, createTasks,
                List.of(planned("One", sprintId, milestoneId), planned("Two", sprintId, milestoneId)));
        ProposalResponse applied = proposals.apply(dev, scrum, batch.id(), ALL);

        assertEquals(List.of("One", "Two"), jdbc.queryForList("select title from tasks where sprint_id = ? "
                + "and milestone_id = ? order by sprint_position", String.class, sprintId, milestoneId));

        long first = applied.results().get(0).source().id();
        ProposalResponse back = proposals.create(context, updateTasks, List.of(new UpdateTasksAction.Item(first,
                null, null, null, null, null, null, null, null, null, null, null, null, null,
                Set.of(UpdateTasksAction.Clear.SPRINT, UpdateTasksAction.Clear.MILESTONE))));
        proposals.apply(dev, scrum, back.id(), ALL);
        assertEquals(1, count("select count(*) from tasks where id = ? and sprint_id is null "
                + "and milestone_id is null", first));
    }

    @Test
    void managementBacklogOrderAndPlanSprintUseRealServices() {
        projectId = project("PLN", ProjectTemplate.SCRUM);
        projectService.setRoles(owner, projectId, owner.getId(), Set.of(ProjectRole.PROJECT_MANAGER,
                ProjectRole.PRODUCT_OWNER, ProjectRole.SCRUM_MASTER));
        long a = task("A").id(), b = task("B").id(), c = task("C").id();
        var before = backlogIds();
        var reorder = ask("reorder_backlog", "{\"items\":[{\"taskId\":"+c+",\"position\":\"TOP\"},"
                +"{\"taskId\":"+b+",\"position\":\"TOP\"}]}");
        assertEquals(before, backlogIds());
        assertTrue(reorder.allItemsRequired());
        assertThrows(BadRequestException.class, () -> proposals.apply(owner, projectId, reorder.id(), ticked(0)));
        apply(reorder);
        assertEquals(List.of(c,b,a), backlogIds());

        var plan = ask("plan_sprint", "{\"items\":[{\"name\":\"Sprint 6\",\"goal\":\"Finish login\",\"highestPriorityCount\":2}]}");
        assertTrue(sprints.list(owner, projectId).isEmpty());
        assertTrue(plan.preview().items().get(0).changes().stream().anyMatch(x -> x.field().equals("start") && x.proposed()!=null));
        apply(plan);
        var sprint = sprints.list(owner, projectId).get(0);
        assertEquals("Sprint 6", sprint.name());
        assertEquals("Finish login", sprint.goal());
        assertEquals(List.of(c,b), sprint.taskIds());
        assertEquals(List.of(a), backlogIds());
    }

    @Test
    void sprintClosureAsksForInputsAndEarlyConfirmationThenRetroIsAtomic() {
        projectId = project("SPR", ProjectTemplate.SCRUM);
        projectService.setRoles(owner, projectId, owner.getId(), Set.of(ProjectRole.PROJECT_MANAGER, ProjectRole.SCRUM_MASTER));
        long taskId = task("Unfinished").id();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        long sprintId = sprints.create(owner, projectId, new SprintRequest("Sprint 5", "Goal", null,
                today.minusDays(1), today.plusDays(2))).id();
        sprints.move(owner,projectId,new team.sprintory_backend.sprint.dto.MoveSprintTaskRequest(taskId,sprintId,null));
        sprints.start(owner,sprintId,new team.sprintory_backend.sprint.dto.StartSprintRequest(null,null,null));
        var proposal = ask("close_sprint", "{\"items\":[{\"sprintId\":"+sprintId+"}]}");
        assertEquals(Set.of("goalAchieved","destination"), proposal.preview().items().get(0).inputs().stream()
                .map(ProposalResponse.InputField::name).collect(java.util.stream.Collectors.toSet()));
        assertTrue(confirmations(proposal).contains(ConfirmationType.EARLY_SPRINT_CLOSE));
        assertThrows(BadRequestException.class, () -> proposals.apply(owner,projectId,proposal.id(),ALL));
        assertEquals(team.sprintory_backend.sprint.models.SprintStatus.ACTIVE,sprints.get(owner,sprintId).status());
        var applied=proposals.apply(owner,projectId,proposal.id(),new ApplyProposalRequest(null,
                Set.of(ConfirmationType.EARLY_SPRINT_CLOSE),null,Map.of("goalAchieved","NO","destination","BACKLOG")));
        assertEquals(ProposalStatus.APPLIED,applied.status(),applied.failureReason());
        assertNull(tasks.get(owner,projectId,taskId).sprintId());
        assertEquals("BACKLOG",applied.results().get(0).inputs().get("destination"));
        var retro=ask("open_retro","{\"items\":[{\"sprintId\":"+sprintId+",\"cards\":["
                +"{\"column\":\"WENT_WELL\",\"body\":\"Clear goal\"},{\"column\":\"TO_IMPROVE\",\"body\":\"Estimate earlier\"}]}]}");
        assertNull(sprints.get(owner,sprintId).retroId());
        apply(retro);
        assertEquals(2,retros.get(owner,sprints.get(owner,sprintId).retroId()).items().size());
    }

    @Test
    void destructiveTaskToolRequiresExactConfirmationAndRestoresCascade() {
        long id=task("Parent").id();
        apply(ask("create_subtasks","{\"parent\":\"PRP-1\",\"subtasks\":[{\"title\":\"Child\"}]}"));
        var deletion=ask("delete_task","{\"items\":[{\"taskId\":"+id+"}]}");
        assertTrue(deletion.destructive());
        assertEquals("PRP-1",deletion.confirmationText());
        assertTrue(deletion.preview().items().get(0).changes().stream().anyMatch(x -> x.field().equals("subtasks") && x.current().contains("Child")));
        assertEquals(List.of("Parent","Child"),titles());
        assertThrows(BadRequestException.class, () -> proposals.apply(owner,projectId,deletion.id(),new ApplyProposalRequest(null,null,"PRP-2")));
        assertEquals(ProposalStatus.APPLIED,proposals.apply(owner,projectId,deletion.id(),new ApplyProposalRequest(null,null," prp-1 ")).status());
        assertTrue(titles().isEmpty());
        var restore=ask("restore_task","{\"items\":[{\"taskId\":"+id+"}]}");
        assertFalse(restore.destructive());
        apply(restore);
        assertEquals(List.of("Parent","Child"),titles());
    }

    @Test
    void columnDeletionNeedsAUserSelectedTargetAndTypedName() {
        long taskId=task("Work").id(), progress=column("In Progress"), todo=column("To Do");
        apply(create(updateTasks,status(taskId,progress)));
        var deletion=ask("delete_board_column","{\"items\":[{\"columnId\":"+progress+"}]}");
        assertTrue(deletion.destructive());
        assertEquals("In Progress",deletion.confirmationText());
        assertEquals("targetColumnId",deletion.preview().items().get(0).inputs().get(0).name());
        assertThrows(BadRequestException.class, () -> proposals.apply(owner,projectId,deletion.id(),
                new ApplyProposalRequest(null,null,"In Progress",Map.of("targetColumnId","999999"))));
        var applied=proposals.apply(owner,projectId,deletion.id(),new ApplyProposalRequest(null,null," in progress ",
                Map.of("targetColumnId",Long.toString(todo))));
        assertEquals(ProposalStatus.APPLIED,applied.status(),applied.failureReason());
        assertEquals(todo,tasks.get(owner,projectId,taskId).statusId());
    }

    @Test
    void dependencyCycleAppearingAfterPreviewFailsWithNormalPath() {
        long a=task("A").id(), b=task("B").id();
        var link=ask("add_dependency","{\"items\":[{\"blockerId\":"+a+",\"blockedId\":"+b+"}]}");
        dependencies.add(owner,b,new DependencyCreateRequest(b,a));
        var failed=proposals.apply(owner,projectId,link.id(),ALL);
        assertEquals(ProposalStatus.FAILED,failed.status());
        assertTrue(failed.failureReason().contains("cycle"),failed.failureReason());
        assertTrue(failed.failureReason().contains("PRP-1") && failed.failureReason().contains("PRP-2"));
        assertTrue(dependencies.get(owner,a).blocks().isEmpty());
    }

    @Test
    void mixedManagementBatchRollsBackWhenSecondActionExceedsDailyTimeLimit() {
        long taskId=task("Work").id();
        long milestoneId=milestones.create(owner,projectId,new MilestoneRequest("Beta",DAY,null)).id();
        LocalDate today=LocalDate.now();
        var batch=ask("management_batch","{\"items\":[{\"actionType\":\"LINK_MILESTONE_TASKS\",\"parameters\":{\"taskId\":"+taskId+",\"milestoneId\":"+milestoneId+"}},"
                +"{\"actionType\":\"LOG_TIME\",\"parameters\":{\"taskId\":"+taskId+",\"workDate\":\""+today+"\",\"minutes\":120}}]}");
        assertNull(tasks.get(owner,projectId,taskId).milestone());
        assertTrue(timeEntries.mine(owner,taskId,true).isEmpty());
        timeEntries.create(owner,taskId,new team.sprintory_backend.timelog.dto.TimeEntryRequest(today,1380,null));
        var failed=proposals.apply(owner,projectId,batch.id(),ALL);
        assertEquals(ProposalStatus.FAILED,failed.status());
        assertTrue(failed.failureReason().contains("24"),failed.failureReason());
        assertNull(tasks.get(owner,projectId,taskId).milestone());
        assertEquals(1,timeEntries.mine(owner,taskId,true).size());
    }

    @Test
    void managementCardsThatChangeNothingAreRefused() {
        long taskId = task("Work").id();
        long milestoneId = milestones.create(owner, projectId, new MilestoneRequest("Beta", DAY, null)).id();
        milestones.setTaskMilestone(owner, taskId, new TaskMilestoneRequest(milestoneId));

        assertEquals("PRP-1 already has these values.", assertThrows(BadRequestException.class,
                () -> create(linkMilestone, new LinkMilestoneAction.Item(taskId, milestoneId))).getMessage());
        assertEquals("dev Proposals is already a member of this project.", assertThrows(BadRequestException.class,
                () -> create(addMember, new AddMemberAction.Item(dev.getId()))).getMessage());
    }

    @Test
    void closedProjectOffersOnlyReopenWriteToolAndReopensThroughLifecycleService() {
        var archive=ask("archive_project","{\"items\":[{}]}");
        assertTrue(archive.destructive());
        var archived=proposals.apply(owner,projectId,archive.id(),new ApplyProposalRequest(null,null,"PRP"));
        assertEquals(ProposalStatus.APPLIED,archived.status(),archived.failureReason());
        var names=registry.callbacksFor(projectAccess.requireMember(projectId,owner,ProjectPermission.VIEW_WORK))
                .stream().map(t -> t.getToolDefinition().name()).toList();
        assertTrue(names.contains("reopen_project"));
        assertFalse(names.contains("delete_task"));
        assertFalse(names.contains("create_tasks"));
        assertFalse(names.contains("management_batch"));
        var reopen=ask("reopen_project","{\"items\":[{}]}");
        assertFalse(reopen.destructive());
        apply(reopen);
        assertEquals(team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE,
                projects.findById(projectId).orElseThrow().getLifecycleStatus());
    }

    @Test
    void managementPermissionsAndKanbanWipLimit() {
        var viewerNames=registry.callbacksFor(projectAccess.requireMember(projectId,viewer,ProjectPermission.VIEW_WORK))
                .stream().map(t->t.getToolDefinition().name()).toList();
        assertFalse(viewerNames.contains("management_batch"));
        assertFalse(viewerNames.contains("delete_task"));
        assertFalse(viewerNames.contains("log_time"));
        var ownerNames=registry.callbacksFor(projectAccess.requireMember(projectId,owner,ProjectPermission.VIEW_WORK))
                .stream().map(t->t.getToolDefinition().name()).toList();
        assertFalse(ownerNames.contains("plan_sprint"));
        long progress=column("In Progress");
        apply(ask("edit_board_column","{\"items\":[{\"columnId\":"+progress+",\"wipLimit\":3}]}"));
        assertEquals(3,count("select wip_limit from project_board_columns where id=?",progress));
        long scrum=project("SMX",ProjectTemplate.SCRUM);
        addToProject(scrum,dev,ProjectRole.SCRUM_MASTER);
        var sm=registry.callbacksFor(projectAccess.requireMember(scrum,dev,ProjectPermission.VIEW_WORK))
                .stream().map(t->t.getToolDefinition().name()).toList();
        assertTrue(sm.contains("close_sprint"));
        assertFalse(sm.contains("cancel_sprint"));
    }

    private List<Long> backlogIds() {
        return jdbc.queryForList("select id from tasks where project_id=? and sprint_id is null and parent_task_id is null "
                + "and deleted_at is null order by backlog_rank,id",Long.class,projectId);
    }

    /** The model calls one write tool; returns the proposal it left. */
    private ProposalResponse ask(String tool, String input) {
        fake.callTool(tool, input, 1, 1);
        fake.reply("Ready to review.", 1, 1);
        var answer = agent.answer(owner, projectId, List.of(), "Please do it");
        assertEquals(1, answer.proposalIds().size(), () -> "no proposal: " + fake.prompts());
        return proposals.get(owner, projectId, answer.proposalIds().get(0));
    }

    private void apply(ProposalResponse proposal) {
        ProposalResponse applied = proposals.apply(owner, projectId, proposal.id(), ALL);
        assertEquals(ProposalStatus.APPLIED, applied.status(), applied.failureReason());
    }

    private void assertFailed(ProposalResponse proposal, String reason) {
        ProposalResponse failed = proposals.apply(owner, projectId, proposal.id(), ALL);
        assertEquals(ProposalStatus.FAILED, failed.status());
        assertEquals(reason, failed.failureReason());
    }

    @SafeVarargs
    private <I> ProposalResponse create(ProposalAction<I> action, I... items) {
        return proposals.create(context(owner), action, List.of(items));
    }

    private ProposalResponse insightAction(String type, long taskId, TaskPriority priority, Long assigneeId) {
        return insightProposals.create(owner, projectId,
                new CreateProposalRequest(type, new CreateProposalRequest.Parameters(taskId, priority, assigneeId)));
    }

    private AiToolContext context(User user) {
        return new AiToolContext(user, projectAccess.requireMember(projectId, user, ProjectPermission.VIEW_WORK),
                new AgentRun());
    }

    private static CreateTasksAction.Item newTask(String title, Long... assignees) {
        return new CreateTasksAction.Item(title, null, null, null, List.of(assignees), null, null, null, null,
                null, null);
    }

    private static CreateTasksAction.Item planned(String title, long sprintId, long milestoneId) {
        return new CreateTasksAction.Item(title, null, null, null, null, null, null, null, null, sprintId,
                milestoneId);
    }

    private static UpdateTasksAction.Item priority(long taskId, TaskPriority priority) {
        return new UpdateTasksAction.Item(taskId, null, null, priority, null, null, null, null, null, null, null,
                null, null, null, null);
    }

    private static UpdateTasksAction.Item status(long taskId, long columnId) {
        return new UpdateTasksAction.Item(taskId, null, null, null, columnId, null, null, null, null, null, null,
                null, null, null, null);
    }

    private static ApplyProposalRequest ticked(Integer... items) {
        return new ApplyProposalRequest(List.of(items), null, null);
    }

    private static ApplyProposalRequest confirmed(ConfirmationType... types) {
        return new ApplyProposalRequest(null, Set.of(types), null);
    }

    private static Set<ConfirmationType> confirmations(ProposalResponse proposal) {
        Set<ConfirmationType> types = new HashSet<>();
        proposal.confirmations().forEach(confirmation -> types.add(confirmation.type()));
        return types;
    }

    private TaskResponse task(String title) {
        return tasks.create(owner, projectId, new CreateTaskRequest(title, null, null, null, null, null, null));
    }

    private List<String> titles() {
        return jdbc.queryForList("select title from tasks where project_id = ? and deleted_at is null order by id",
                String.class, projectId);
    }

    private long column(String name) {
        return count("select id from project_board_columns where project_id = ? and name = '" + name + "'", projectId);
    }

    private long count(String sql, Object... arguments) {
        return jdbc.queryForObject(sql, Long.class, arguments);
    }

    private User person(String name, Role role) {
        User user = users.save(User.builder().firstName(name).lastName("Proposals")
                .email(name + "-" + UUID.randomUUID() + "@example.com").enabled(true).build());
        workspaceMembers.save(WorkspaceMember.builder().workspace(workspace).user(user).role(role).build());
        return user;
    }

    private long project(String key, ProjectTemplate template) {
        return projectService.create(owner, workspace.getId(),
                new CreateProjectRequest(key + " project", key, template, null)).id();
    }

    private void addToProject(long project, User user, ProjectRole role) {
        projectMembers.save(ProjectMember.builder().project(projects.getReferenceById(project)).user(user)
                .roles(new HashSet<>(Set.of(role))).build());
    }
}
