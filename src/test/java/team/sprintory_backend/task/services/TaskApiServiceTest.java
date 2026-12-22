package team.sprintory_backend.task.services;

import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.services.SprintScopeHistoryWriter;
import team.sprintory_backend.dependency.dto.DependencyTaskSummary;
import team.sprintory_backend.schedule.services.ScheduleService;
import team.sprintory_backend.dependency.services.UnblockedTracker;
import team.sprintory_backend.dependency.services.BlockedStateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.models.AuditTargetType;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.common.richtext.RichTextDocument;
import team.sprintory_backend.common.richtext.RichTextMention;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.mention.exceptions.InvalidMentionException;
import team.sprintory_backend.mention.services.MentionService;
import team.sprintory_backend.notification.events.Mentioned;
import team.sprintory_backend.notification.events.TaskAssigned;
import team.sprintory_backend.notification.events.TaskAutoMoveSkipped;
import team.sprintory_backend.notification.events.TaskCreated;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectBoard;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectBoardColumnRepository;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.project.strategy.KanbanBoardStrategy;
import team.sprintory_backend.project.strategy.ProjectBoardStrategies;
import team.sprintory_backend.project.strategy.ScrumBoardStrategy;
import team.sprintory_backend.task.api.TaskListOrder;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.MoveTaskRequest;
import team.sprintory_backend.task.dto.ReorderBacklogRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.dto.UpdateTaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import team.sprintory_backend.workspace.models.Workspace;
import tools.jackson.databind.json.JsonMapper;
import team.sprintory_backend.github.repositories.GitHubLinkRepository;
import team.sprintory_backend.project.models.BoardColumnCategory;
import java.util.Map;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/** Pure service tests: access and every repository are mocked, so no database or Spring context. */
class TaskApiServiceTest {
    private static final Long PROJECT_ID = 3L;

    private ProjectAccess access;
    private TaskRepository taskRepository;
    private ProjectRepository projectRepository;
    private ProjectMemberRepository projectMemberRepository;
    private ProjectBoardColumnRepository columnRepository;
    private UserRepository userRepository;
    private AuditLogService auditLog;
    private ApplicationEventPublisher events;
    private TaskStatusHistoryService history;
    private MentionService mentions;
    private BlockedStateService blockedState;
    private TaskApiService service;
    private User user;
    private Workspace workspace;
    private Project project;
    private ProjectBoardColumn firstColumn;

    @BeforeEach
    void setUp() {
        access = mock(ProjectAccess.class);
        taskRepository = mock(TaskRepository.class);
        projectRepository = mock(ProjectRepository.class);
        projectMemberRepository = mock(ProjectMemberRepository.class);
        columnRepository = mock(ProjectBoardColumnRepository.class);
        userRepository = mock(UserRepository.class);
        auditLog = mock(AuditLogService.class);
        events = mock(ApplicationEventPublisher.class);
        history = mock(TaskStatusHistoryService.class);
        mentions = mock(MentionService.class);
        blockedState = mock(BlockedStateService.class);
        service = new TaskApiService(access, taskRepository, projectRepository, projectMemberRepository,
                columnRepository, userRepository,
                new ProjectBoardStrategies(List.of(new ScrumBoardStrategy(), new KanbanBoardStrategy())),
                history, auditLog, events,
                new TaskContent(new RichTextParser(JsonMapper.builder().build()), mentions, events), mock(SprintScopeHistoryWriter.class), blockedState, mock(UnblockedTracker.class),
                mock(GitHubLinkRepository.class), mock(ScheduleService.class),
                mock(team.sprintory_backend.ai.services.TaskRiskService.class));
        user = User.builder().id(42L).firstName("Ada").lastName("Lovelace")
                .email("ada@example.com").build();

        workspace = Workspace.builder().id(9L).name("Acme").slug("acme").build();
        project = Project.builder().id(PROJECT_ID).workspace(workspace).name("Mobile App").key("MOB")
                .template(ProjectTemplate.KANBAN).build();
        ProjectBoard board = new ProjectBoard(project);
        firstColumn = column(board, 11L, "Backlog", 0);
        when(columnRepository.findByBoardProjectIdOrderByPositionAscIdAsc(PROJECT_ID))
                .thenReturn(List.of(firstColumn, column(board, 12L, "To Do", 1)));
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS))
                .thenReturn(new ProjectAccessResult(project, null, null, Set.of(ProjectPermission.EDIT_TASKS)));
        when(projectRepository.findLastTaskNumber(PROJECT_ID)).thenReturn(42);
        when(taskRepository.save(any(Task.class))).thenAnswer(call -> {
            Task saved = call.getArgument(0);
            saved.setId(500L);
            return saved;
        });
    }

    // --- create ---

    @Test
    void createGivesTheNextKeyTheDefaultsAndTheBoardsFirstColumn() {
        when(taskRepository.findMaxBoardPosition(PROJECT_ID, 11L)).thenReturn(3 * TaskRanks.GAP);

        TaskResponse response = service.create(user, PROJECT_ID,
                new CreateTaskRequest("  Fix login  ", null, null, null, null,
                        List.of(" backend ", "Backend", "R09"), "  "));

        // Project lock must precede the initial column lookup, otherwise a concurrent
        // column deletion could attach a new task to a soft-deleted column.
        InOrder order = inOrder(projectRepository, columnRepository, taskRepository);
        order.verify(projectRepository).incrementTaskNumber(PROJECT_ID);
        order.verify(columnRepository).findByBoardProjectIdOrderByPositionAscIdAsc(PROJECT_ID);
        order.verify(projectRepository).findLastTaskNumber(PROJECT_ID);
        order.verify(taskRepository).findMaxBoardPosition(PROJECT_ID, 11L);
        assertEquals(4 * TaskRanks.GAP, savedTask().getBoardPosition(), "last in its column");
        assertEquals(TaskRanks.GAP, savedTask().getBacklogRank(), "first task of the backlog");
        assertEquals("MOB-42", response.key());
        assertEquals(42, savedTask().getNumber());
        assertEquals("Fix login", response.title());
        assertEquals(TaskType.TASK, response.type());
        assertEquals(TaskPriority.MEDIUM, response.priority());
        assertEquals(11L, response.statusId());
        assertEquals("Backlog", response.statusName());
        assertNull(response.assigneeId());
        assertNull(response.sprintId());
        assertNull(response.description());
        assertEquals(List.of("R09", "backend"), response.labels());
        assertEquals(PROJECT_ID, response.projectId());
        // Without an assignee only the creator's auto-watch event goes out.
        Task created = savedTask();
        verify(events).publishEvent(new TaskCreated(created, user));
        verify(events, never()).publishEvent(any(TaskAssigned.class));
    }

    @Test
    void createKeepsTheGivenFieldsAndAcceptsAProjectMemberAsAssignee() {
        User assignee = User.builder().id(7L).build();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(true);
        when(userRepository.getReferenceById(7L)).thenReturn(assignee);

        TaskResponse response = service.create(user, PROJECT_ID, new CreateTaskRequest("Crash on start",
                TaskType.BUG, TaskPriority.HIGHEST, 7L, 3, null, doc("Steps to reproduce")));

        assertEquals(TaskType.BUG, response.type());
        assertEquals(TaskPriority.HIGHEST, response.priority());
        assertEquals(7L, response.assigneeId());
        assertEquals(3, response.estimate());
        assertEquals(doc("Steps to reproduce"), response.description());
        assertEquals(List.of(), response.labels());
        Task created = savedTask();
        verify(events).publishEvent(new TaskCreated(created, user));
        verify(events).publishEvent(new TaskAssigned(created, user, assignee, true));
    }

    @Test
    void creationNotifiesEachUniqueAssigneeAndMarksOneBatch() {
        User first = User.builder().id(7L).build();
        User second = User.builder().id(8L).build();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(true);
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 8L)).thenReturn(true);
        when(userRepository.getReferenceById(7L)).thenReturn(first);
        when(userRepository.getReferenceById(8L)).thenReturn(second);
        TaskResponse response = service.create(user, PROJECT_ID, new CreateTaskRequest("Shared", null, null,
                null, null, null, null, null, null, List.of(8L, 7L, 8L)));
        assertEquals(List.of(7L, 8L), response.assigneeIds());
        Task created = savedTask();
        verify(events).publishEvent(new TaskAssigned(created, user, first, true, true));
        verify(events).publishEvent(new TaskAssigned(created, user, second, true, false));
    }

    @Test
    void createRefusesAnAssigneeWhoIsNotInTheProject() {
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(false);

        BadRequestException e = assertThrows(BadRequestException.class, () -> service.create(user, PROJECT_ID,
                new CreateTaskRequest("Fix login", null, null, 7L, null, null, null)));

        assertEquals("The assignee must be a member of this project.", e.getMessage());
        verify(projectRepository, never()).incrementTaskNumber(anyLong());
        verify(taskRepository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void createIsRefusedBeforeAnythingIsWrittenWhenTheCallerMayNotEditTasks() {
        doThrow(new AccessDeniedException("viewer"))
                .when(access).requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS);

        assertThrows(AccessDeniedException.class, () -> service.create(user, PROJECT_ID,
                new CreateTaskRequest("Fix bug", null, null, null, null, null, null)));
        verify(projectRepository, never()).incrementTaskNumber(anyLong());
        verify(taskRepository, never()).save(any());
        verifyNoInteractions(events);
    }

    // --- get ---

    @Test
    void getReturnsTheTaskOfThisProject() {
        Task task = givenTask();

        TaskResponse response = service.get(user, PROJECT_ID, 5L);

        verify(access).require(PROJECT_ID, user, ProjectPermission.VIEW_WORK);
        assertEquals(task.getKey(), response.key());
        assertEquals("To Do", response.statusName());
    }

    @Test
    void getGivesNotFoundForAMissingDeletedOrOtherProjectsTask() {
        when(taskRepository.findByIdAndProjectId(anyLong(), anyLong())).thenReturn(Optional.empty());

        ResourceNotFoundException e = assertThrows(ResourceNotFoundException.class,
                () -> service.get(user, PROJECT_ID, 5L));
        assertEquals("Task not found.", e.getMessage());
    }

    // --- update ---

    @Test
    void updateChangesOnlyTheFieldsThatAreSent() {
        Task task = givenTask();
        ProjectBoardColumn done = column(new ProjectBoard(project), 14L, "Done", 3);
        when(columnRepository.findByIdAndBoardProjectId(14L, PROJECT_ID)).thenReturn(Optional.of(done));

        TaskResponse response = service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(" New title ",
                TaskType.STORY, TaskPriority.LOW, 14L, null, 8, List.of("ui"), doc("Details"), false, false, false));

        verify(access).requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS);
        assertEquals("New title", response.title());
        assertEquals(TaskType.STORY, response.type());
        assertEquals(TaskPriority.LOW, response.priority());
        assertEquals(14L, response.statusId());
        assertEquals(TaskRanks.GAP, task.getBoardPosition(), "last in the new, empty column");
        verify(projectRepository).lockById(PROJECT_ID);
        assertEquals(8, response.estimate());
        assertEquals(List.of("ui"), response.labels());
        assertEquals(doc("Details"), response.description());
        assertEquals(7L, response.assigneeId(), "assignee was not sent, so it is unchanged");
        assertEquals("MOB-5", task.getKey());
    }

    @Test
    void titleOnlyUpdateDoesNotLockProject() {
        givenTask();

        TaskResponse updated = service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest("New title", null, null, null, null,
                        null, null, null, false, false, false));

        assertEquals("New title", updated.title());
        verify(projectRepository, never()).lockById(anyLong());
    }

    @Test
    void updateWithNothingSentChangesNothing() {
        Task task = givenTask();

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null,
                null, null, null, false, false, false));

        assertEquals("Old title", task.getTitle());
        assertEquals(TaskType.BUG, task.getType());
        assertEquals(2, task.getEstimate());
        assertEquals(Set.of("backend"), task.getLabels());
        assertEquals("Old description", task.getDescription());
        assertEquals(7L, task.getAssignee().getId());
    }

    @Test
    void updateClearFlagsAndAnEmptyLabelListClearTheirFields() {
        Task task = givenTask();

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null,
                null, List.of(), null, true, true, true));

        assertNull(task.getAssignee());
        assertNull(task.getEstimate());
        assertNull(task.getDescription());
        assertTrue(task.getLabels().isEmpty());
    }

    @Test
    void updateRefusesAStatusThatIsNotAColumnOfThisProject() {
        givenTask();
        when(columnRepository.findByIdAndBoardProjectId(99L, PROJECT_ID)).thenReturn(Optional.empty());

        BadRequestException e = assertThrows(BadRequestException.class, () -> service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, 99L, null, null, null, null, false, false, false)));
        assertEquals("The status must be a column of this project's board.", e.getMessage());
    }

    @Test
    void updateRefusesAnAssigneeWhoIsNotInTheProject() {
        givenTask();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 9L)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, null, 9L, null, null, null, false, false, false)));
        verifyNoInteractions(events);
    }

    @Test
    void updateToAnotherAssigneePublishesTheAssignment() {
        Task task = givenTask();
        User grace = User.builder().id(9L).build();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 9L)).thenReturn(true);
        when(userRepository.getReferenceById(9L)).thenReturn(grace);

        service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, null, 9L, null, null, null, false, false, false));

        assertSame(grace, task.getAssignee());
        verify(events).publishEvent(new TaskAssigned(task, user, grace));
    }

    @Test
    void updateToTheSameAssigneePublishesNothing() {
        givenTask();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 7L)).thenReturn(true);
        when(userRepository.getReferenceById(7L)).thenReturn(User.builder().id(7L).build());

        service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, null, 7L, null, null, null, false, false, false));

        verifyNoInteractions(events);
    }

    @Test
    void anUnassignedTaskGettingAnAssigneePublishesTheAssignment() {
        Task task = givenTask();
        task.setAssignee(null);
        User grace = User.builder().id(9L).build();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 9L)).thenReturn(true);
        when(userRepository.getReferenceById(9L)).thenReturn(grace);

        service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, null, 9L, null, null, null, false, false, false));

        verify(events).publishEvent(new TaskAssigned(task, user, grace));
    }

    @Test
    void clearingTheAssigneePublishesNothing() {
        givenTask();

        service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest(null, null, null, null, null, null, null, null, true, false, false));

        verifyNoInteractions(events);
    }

    // --- description and mentions (PMP-136) ---

    @Test
    void aPlainTextDescriptionIsRefusedBeforeAnythingIsWritten() {
        assertThrows(InvalidRichTextException.class, () -> service.create(user, PROJECT_ID,
                new CreateTaskRequest("Fix login", null, null, null, null, null, "Steps to reproduce")));

        verify(projectRepository, never()).incrementTaskNumber(anyLong());
        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(events, history);
    }

    @Test
    void aDescriptionIsStoredNormalized() {
        String sent = "{\"type\":\"doc\",\"class\":\"x\",\"content\":[{\"type\":\"paragraph\",\"content\":"
                + "[{\"type\":\"text\",\"text\":\"Hi\"}]}]}";

        TaskResponse response = service.create(user, PROJECT_ID,
                new CreateTaskRequest("Fix login", null, null, null, null, null, sent));

        assertEquals(doc("Hi"), response.description());
    }

    @Test
    void anEmptyDocumentMeansNoDescription() {
        TaskResponse response = service.create(user, PROJECT_ID, new CreateTaskRequest("Fix login", null, null,
                null, null, null, "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}"));

        assertNull(response.description());
        verifyNoInteractions(mentions);
    }

    @Test
    void creatingWithMentionsTellsTheMentionedPeople() {
        String description = docWith(text("Ask "), mention(31));
        when(mentions.newlyMentionedUserIds(eq(project), any(RichTextDocument.class), isNull()))
                .thenReturn(Set.of(31L));

        service.create(user, PROJECT_ID, new CreateTaskRequest("Fix login", null, null, null, null, null, description));

        Task saved = savedTask();
        verify(events).publishEvent(new Mentioned(saved, user, Set.of(31L), "Ask @Damir"));
    }

    @Test
    void aDescriptionWithoutNewMentionsPublishesNoMention() {
        service.create(user, PROJECT_ID, new CreateTaskRequest("Fix login", null, null, null, null, null, doc("Hi")));

        verify(events, never()).publishEvent(any(Mentioned.class));
    }

    @Test
    void anOutsiderMentionIsRefusedBeforeAnythingIsWritten() {
        when(mentions.newlyMentionedUserIds(eq(project), any(RichTextDocument.class), isNull()))
                .thenThrow(new InvalidMentionException("Only members of this project can be mentioned."));

        assertThrows(InvalidMentionException.class, () -> service.create(user, PROJECT_ID,
                new CreateTaskRequest("Fix login", null, null, null, null, null, docWith(mention(99)))));
        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(events);
    }

    @Test
    void editingComparesTheNewMentionsWithTheStoredDescription() {
        Task task = givenTask();
        task.setDescription(docWith(mention(31)));
        when(mentions.newlyMentionedUserIds(eq(project), any(RichTextDocument.class), any(RichTextDocument.class)))
                .thenReturn(Set.of(17L));

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null, null, null,
                docWith(mention(31), mention(17)), false, false, false));

        ArgumentCaptor<RichTextDocument> previous = ArgumentCaptor.forClass(RichTextDocument.class);
        verify(mentions).newlyMentionedUserIds(eq(project), any(RichTextDocument.class), previous.capture());
        assertEquals(Set.of(RichTextMention.user(31)), previous.getValue().mentions());
        verify(events).publishEvent(new Mentioned(task, user, Set.of(17L), "@Damir@Damir"));
    }

    @Test
    void editingAnOldPlainTextDescriptionTreatsEveryMentionAsNew() {
        givenTask(); // its description is the plain text "Old description"

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null, null, null,
                docWith(mention(31)), false, false, false));

        verify(mentions).newlyMentionedUserIds(eq(project), any(RichTextDocument.class), isNull());
    }

    @Test
    void clearingOrNotSendingTheDescriptionChecksNoMentions() {
        Task task = givenTask();

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest("New", null, null, null, null, null, null,
                null, false, false, false));
        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null, null, null,
                null, false, false, true));

        assertNull(task.getDescription());
        verifyNoInteractions(mentions);
    }

    // --- history (PMP-133) ---

    @Test
    void createRecordsTheCreation() {
        service.create(user, PROJECT_ID, new CreateTaskRequest("Fix login", null, null, null, null, null, null));

        Task saved = savedTask();
        verify(history).recordCreated(saved, user);
    }

    @Test
    void updateHandsTheFieldsBeforeAndAfterToTheHistory() {
        Task task = givenTask();
        task.setAssignee(User.builder().id(7L).firstName("Grace").lastName("Hopper").build());
        User linus = User.builder().id(9L).firstName("Linus").lastName("Torvalds").build();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 9L)).thenReturn(true);
        when(userRepository.getReferenceById(9L)).thenReturn(linus);

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(" New title ", null, TaskPriority.LOW, null,
                9L, 5, List.of("ui", "api"), doc("New description"), false, false, false));

        verify(history).recordChanges(task,
                new TaskSnapshot("Old title", "BUG", "HIGH", "Grace Hopper", "2", null, "backend", "Old description"),
                new TaskSnapshot("New title", "BUG", "LOW", "Linus Torvalds", "5", null, "api, ui", doc("New description")),
                user);
    }

    @Test
    void updateWithNothingSentHandsEqualSnapshots() {
        Task task = givenTask();

        service.update(user, PROJECT_ID, 5L, new UpdateTaskRequest(null, null, null, null, null,
                null, null, null, false, false, false));

        TaskSnapshot same = TaskSnapshot.of(task);
        verify(history).recordChanges(task, same, same, user);
    }

    @Test
    void aRefusedUpdateRecordsNothing() {
        givenTask();
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, 9L)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest("New", null, null, null, 9L, null, null, null, false, false, false)));
        verifyNoInteractions(history);
    }

    @Test
    void deletingASubtaskOnItsOwnIsRecordedOnTheParent() {
        Task parent = otherTask(4L, firstColumn, 0, 0);
        Task subtask = givenTask();
        subtask.setParent(parent);

        service.delete(user, PROJECT_ID, 5L);

        verify(history).recordSubtaskRemoved(parent, subtask, user);
    }

    @Test
    void deletingATopLevelTaskRecordsNoSubtaskEntry() {
        givenTask();
        when(taskRepository.findByParentIdOrderByIdAsc(5L)).thenReturn(List.of());

        service.delete(user, PROJECT_ID, 5L);

        verifyNoInteractions(history);
    }

    @Test
    void restoreIsRecordedOnTheTask() {
        Task task = givenTask();
        when(taskRepository.restoreOne(PROJECT_ID, 5L, 11L, "ada@example.com")).thenReturn(1);

        service.restore(user, PROJECT_ID, 5L);

        verify(history).recordRestored(task, user);
        verify(history, never()).recordSubtaskAdded(any(), any(), any());
    }

    @Test
    void restoringASubtaskOnItsOwnAlsoAddsItBackToTheParent() {
        Task parent = otherTask(4L, firstColumn, 0, 0);
        Task subtask = givenTask();
        subtask.setParent(parent);
        when(taskRepository.restoreOne(PROJECT_ID, 5L, 11L, "ada@example.com")).thenReturn(1);

        service.restore(user, PROJECT_ID, 5L);

        verify(history).recordRestored(subtask, user);
        verify(history).recordSubtaskAdded(parent, subtask, user);
    }

    @Test
    void aRestoreOfATaskThatIsNotDeletedRecordsNothing() {
        when(taskRepository.restoreOne(PROJECT_ID, 5L, 11L, "ada@example.com")).thenReturn(0);

        assertThrows(ResourceNotFoundException.class, () -> service.restore(user, PROJECT_ID, 5L));
        verifyNoInteractions(history);
    }

    // --- delete ---

    @Test
    void deleteOnlyMarksTheTaskAsDeleted() {
        Task task = givenTask();

        service.delete(user, PROJECT_ID, 5L);

        verify(access).requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS);
        assertNotNull(task.getDeletedAt());
        verify(taskRepository).save(task);
        verify(taskRepository, never()).delete(any(Task.class));
    }

    @Test
    void deleteWritesTheTaskKeyAndTitleToTheAuditLog() {
        Task task = givenTask();

        service.delete(user, PROJECT_ID, 5L);

        // The fixture's save stub assigns id 500, hence task.getId() rather than 5.
        verify(auditLog).record(same(workspace), same(user), eq(AuditAction.TASK_DELETED),
                eq(new AuditTarget(AuditTargetType.TASK, task.getId(), "MOB-5 Old title")), same(project));
    }

    @Test
    void deleteGivesNotFoundForATaskThatIsAlreadyDeleted() {
        when(taskRepository.findByIdAndProjectId(5L, PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(user, PROJECT_ID, 5L));
        verifyNoInteractions(auditLog);
    }

    @Test
    void deleteRefusedByTheAccessCheckWritesNoAuditEntry() {
        givenTask();
        // Stands for every refusal ProjectAccess makes: 404 non-member, 403 Viewer, 409 archived.
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS))
                .thenThrow(new AccessDeniedException("EDIT_TASKS required."));

        assertThrows(AccessDeniedException.class, () -> service.delete(user, PROJECT_ID, 5L));
        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(auditLog);
    }

    @Test
    void aTaskOfAnEndedSprintCannotBeEditedMovedOrDeleted() {
        Task task = givenTask();
        Sprint sprint = new Sprint();
        sprint.setStatus(SprintStatus.COMPLETED);
        task.setSprint(sprint);

        assertThrows(SprintConflictException.class, () -> service.update(user, PROJECT_ID, 5L,
                new UpdateTaskRequest("New title", null, null, null, null, null, null, null, false, false, false)));
        assertThrows(SprintConflictException.class,
                () -> service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(12L, null)));
        assertThrows(SprintConflictException.class, () -> service.delete(user, PROJECT_ID, 5L));
        assertEquals("Old title", task.getTitle());
        assertNull(task.getDeletedAt());
        verifyNoInteractions(auditLog, history);
    }

    // --- order on the board ---

    @Test
    void moveOnBoardTakesTheMidpointBetweenItsNewNeighbours() {
        Task task = givenTask();
        ProjectBoardColumn done = givenColumn(14L, "Done");
        Task after = otherTask(6L, done, 2 * TaskRanks.GAP, 0);
        Task next = otherTask(8L, done, 3 * TaskRanks.GAP, 0);
        when(taskRepository.findNextInColumn(eq(PROJECT_ID), eq(14L), eq(5L), eq(2 * TaskRanks.GAP), any(Pageable.class)))
                .thenReturn(List.of(next));

        TaskResponse response = service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(14L, 6L));

        verify(access).requireActive(PROJECT_ID, user, ProjectPermission.EDIT_TASKS);
        verify(projectRepository).lockById(PROJECT_ID);
        assertEquals(14L, response.statusId());
        assertEquals(2 * TaskRanks.GAP + TaskRanks.GAP / 2, task.getBoardPosition());
        assertEquals(2 * TaskRanks.GAP, after.getBoardPosition(), "neighbours are not touched");
    }

    @Test
    void moveOnBoardToTheTopOfAnEmptyColumn() {
        Task task = givenTask();
        givenColumn(14L, "Done");
        when(taskRepository.findNextInColumn(eq(PROJECT_ID), eq(14L), eq(5L), eq(Long.MIN_VALUE), any(Pageable.class)))
                .thenReturn(List.of());

        service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(14L, null));

        assertEquals(TaskRanks.GAP, task.getBoardPosition());
    }

    @Test
    void moveOnBoardRenumbersTheColumnWhenThereIsNoRoom() {
        Task task = givenTask();
        ProjectBoardColumn done = givenColumn(14L, "Done");
        Task after = otherTask(6L, done, 10, 0);
        Task next = otherTask(8L, done, 11, 0);
        when(taskRepository.findNextInColumn(eq(PROJECT_ID), eq(14L), eq(5L), eq(10L), any(Pageable.class)))
                .thenReturn(List.of(next));
        when(taskRepository.findColumnInBoardOrder(PROJECT_ID, 14L)).thenReturn(List.of(after, next));

        service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(14L, 6L));

        assertEquals(TaskRanks.GAP, after.getBoardPosition());
        assertEquals(2 * TaskRanks.GAP, task.getBoardPosition());
        assertEquals(3 * TaskRanks.GAP, next.getBoardPosition());
    }

    @Test
    void moveOnBoardRefusesANeighbourFromAnotherColumnOrTheTaskItself() {
        givenTask();
        givenColumn(14L, "Done");
        otherTask(6L, givenColumn(13L, "In Progress"), TaskRanks.GAP, 0);

        BadRequestException other = assertThrows(BadRequestException.class,
                () -> service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(14L, 6L)));
        assertEquals("The task to place it after must be in the target column.", other.getMessage());
        BadRequestException itself = assertThrows(BadRequestException.class,
                () -> service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(14L, 5L)));
        assertEquals("A task cannot be placed after itself.", itself.getMessage());
    }

    @Test
    void moveOnBoardRefusesAColumnOfAnotherProject() {
        givenTask();
        when(columnRepository.findByIdAndBoardProjectId(99L, PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class,
                () -> service.moveOnBoard(user, PROJECT_ID, 5L, new MoveTaskRequest(99L, null)));
    }

    // --- order in the backlog ---

    @Test
    void moveInBacklogTakesTheMidpointAndNeedsManageBacklog() {
        project.setTemplate(ProjectTemplate.SCRUM);
        givenBacklogAccess();
        Task task = givenTask();
        otherTask(6L, task.getStatus(), 0, TaskRanks.GAP);
        Task next = otherTask(8L, task.getStatus(), 0, 2 * TaskRanks.GAP);
        when(taskRepository.findNextInBacklog(eq(PROJECT_ID), eq(5L), eq(TaskRanks.GAP), any(Pageable.class)))
                .thenReturn(List.of(next));

        service.moveInBacklog(user, PROJECT_ID, 5L, new ReorderBacklogRequest(6L));

        verify(access).requireActive(PROJECT_ID, user, ProjectPermission.MANAGE_BACKLOG);
        verify(projectRepository).lockById(PROJECT_ID);
        assertEquals(TaskRanks.GAP + TaskRanks.GAP / 2, task.getBacklogRank());
    }

    @Test
    void moveInBacklogRenumbersTheBacklogWhenThereIsNoRoom() {
        project.setTemplate(ProjectTemplate.SCRUM);
        givenBacklogAccess();
        Task task = givenTask();
        Task after = otherTask(6L, task.getStatus(), 0, 7);
        Task next = otherTask(8L, task.getStatus(), 0, 8);
        when(taskRepository.findNextInBacklog(eq(PROJECT_ID), eq(5L), eq(7L), any(Pageable.class)))
                .thenReturn(List.of(next));
        when(taskRepository.findProjectInBacklogOrder(PROJECT_ID)).thenReturn(List.of(after, next, task));

        service.moveInBacklog(user, PROJECT_ID, 5L, new ReorderBacklogRequest(6L));

        assertEquals(TaskRanks.GAP, after.getBacklogRank());
        assertEquals(2 * TaskRanks.GAP, task.getBacklogRank());
        assertEquals(3 * TaskRanks.GAP, next.getBacklogRank());
    }

    @Test
    void moveInBacklogIsRefusedInKanban() {
        givenBacklogAccess();
        givenTask();

        BadRequestException e = assertThrows(BadRequestException.class,
                () -> service.moveInBacklog(user, PROJECT_ID, 5L, new ReorderBacklogRequest(null)));
        assertEquals("This project has no backlog to reorder; move the task on the board.", e.getMessage());
        verify(projectRepository, never()).lockById(anyLong());
    }

    @Test
    void moveInBacklogIsRefusedWithoutManageBacklog() {
        doThrow(new AccessDeniedException("not the Product Owner"))
                .when(access).requireActive(PROJECT_ID, user, ProjectPermission.MANAGE_BACKLOG);

        assertThrows(AccessDeniedException.class,
                () -> service.moveInBacklog(user, PROJECT_ID, 5L, new ReorderBacklogRequest(null)));
    }

    // --- list ---

    @Test
    void listReturnsAPageInTheRequestedOrderAfterCheckingViewWork() {
        Task task = givenTask();
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(task), PageRequest.of(1, 10), 11));
        var filters = new TaskSearchFilters("mob", "BUG", null, null, null, null);

        PageResponse<TaskResponse> page = service.list(user, PROJECT_ID, filters, TaskListOrder.BOARD,
                PageRequest.of(1, 10));

        verify(access).require(PROJECT_ID, user, ProjectPermission.VIEW_WORK);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(taskRepository).findAll(any(Specification.class), pageable.capture());
        assertEquals(PageRequest.of(1, 10, TaskListOrder.BOARD.sort()), pageable.getValue());
        assertEquals(List.of("MOB-5"), page.content().stream().map(TaskResponse::key).toList());
        assertEquals(11, page.totalElements());
    }

    @Test
    void listIsRefusedBeforeQueryingWithoutViewWork() {
        doThrow(new AccessDeniedException("workspace admin, not in the project"))
                .when(access).require(PROJECT_ID, user, ProjectPermission.VIEW_WORK);

        assertThrows(AccessDeniedException.class, () -> service.list(user, PROJECT_ID,
                new TaskSearchFilters(null, null, null, null, null, null), TaskListOrder.NEWEST,
                PageRequest.of(0, 20)));
        verify(taskRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    /** docs/milestones-docs.md §5: the task's milestone; a subtask shows its parent's. */
    @Test
    void responsesCarryTheMilestoneAndASubtaskShowsItsParents() {
        Task task = givenTask();
        var date = java.time.LocalDate.of(2026, 12, 15);
        var beta = new team.sprintory_backend.milestone.models.Milestone(project, "Beta release", date, null, user);
        beta.setId(4L);
        task.setMilestone(beta);
        Task subtask = otherTask(6L, task.getStatus(), 0, 0);
        subtask.setParent(task);

        var expected = new team.sprintory_backend.milestone.dto.MilestoneSummary(4L, "Beta release", date);
        assertEquals(expected, service.get(user, PROJECT_ID, 5L).milestone());
        assertEquals(expected, service.get(user, PROJECT_ID, 6L).milestone());
        task.setMilestone(null);
        assertNull(service.get(user, PROJECT_ID, 5L).milestone());
    }

    /** MOB-5 in To Do: a bug with an assignee, estimate, label and description. */
    private Task givenTask() {
        Task task = Task.builder().id(5L).project(project).number(5).key("MOB-5").title("Old title")
                .type(TaskType.BUG).priority(TaskPriority.HIGH)
                .status(column(new ProjectBoard(project), 12L, "To Do", 1))
                .assignee(User.builder().id(7L).build()).estimate(2).description("Old description")
                .labels(new HashSet<>(Set.of("backend"))).build();
        when(taskRepository.findByIdAndProjectId(5L, PROJECT_ID)).thenReturn(Optional.of(task));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(call -> call.getArgument(0));
        return task;
    }

    /** Another task of the project, findable by id, at the given board position and backlog rank. */
    private Task otherTask(Long id, ProjectBoardColumn status, long boardPosition, long backlogRank) {
        Task task = Task.builder().id(id).project(project).number(id.intValue()).key("MOB-" + id)
                .title("Task " + id).type(TaskType.TASK).priority(TaskPriority.MEDIUM).status(status)
                .boardPosition(boardPosition).backlogRank(backlogRank).build();
        when(taskRepository.findByIdAndProjectId(id, PROJECT_ID)).thenReturn(Optional.of(task));
        return task;
    }

    private ProjectBoardColumn givenColumn(Long id, String name) {
        ProjectBoardColumn column = column(new ProjectBoard(project), id, name, id.intValue());
        when(columnRepository.findByIdAndBoardProjectId(id, PROJECT_ID)).thenReturn(Optional.of(column));
        return column;
    }

    private void givenBacklogAccess() {
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.MANAGE_BACKLOG))
                .thenReturn(new ProjectAccessResult(project, null, null, Set.of(ProjectPermission.MANAGE_BACKLOG)));
    }

    private Task savedTask() {
        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(saved.capture());
        return saved.getValue();
    }

    /** A one-paragraph TipTap document, already in the normalized form the backend stores. */
    private static String doc(String text) {
        return docWith(text(text));
    }

    // --- R28 auto-move on a merged pull request ---

    @Test
    void aMergedPullRequestMovesTheTaskLastIntoTheFirstDoneColumnAsGitHubAndTheAssignee() {
        ProjectBoardColumn done = withDoneColumn();
        when(taskRepository.findMaxBoardPosition(PROJECT_ID, 13L)).thenReturn(2 * TaskRanks.GAP);
        Task task = githubTask(user);

        assertTrue(service.moveToDoneByGitHub(task, 12));

        verify(history).record(task, firstColumn, done, user, "GitHub (PR #12) - Ada Lovelace");
        assertEquals(done, task.getStatus());
        assertEquals(3 * TaskRanks.GAP, task.getBoardPosition(), "last in the Done column");
    }

    @Test
    void anUnassignedTaskIsMovedByGitHubAloneWithNoActor() {
        ProjectBoardColumn done = withDoneColumn();
        Task task = githubTask(null);

        assertTrue(service.moveToDoneByGitHub(task, 12));

        verify(history).record(task, firstColumn, done, null, "GitHub (PR #12)");
    }

    @Test
    void aMergedPullRequestMovesASubtaskToDoneAndLeavesItsPosition() {
        ProjectBoardColumn done = withDoneColumn();
        Task subtask = githubTask(user);
        subtask.setId(6L);
        subtask.setParent(githubTask(user));
        subtask.setBoardPosition(0L);

        assertTrue(service.moveToDoneByGitHub(subtask, 12));

        verify(history).record(subtask, firstColumn, done, user, "GitHub (PR #12) - Ada Lovelace");
        assertEquals(done, subtask.getStatus());
        assertEquals(0L, subtask.getBoardPosition());
    }

    @Test
    void aTaskAlreadyDoneIsLeftAloneSilently() {
        Task task = githubTask(user);
        task.setStatus(withDoneColumn());

        assertFalse(service.moveToDoneByGitHub(task, 12));

        verify(history, never()).record(any(), any(), any(), any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void aBlockedTaskWithOpenSubtasksIsNotMovedAndItsWatchersAreToldWhy() {
        withDoneColumn();
        Task task = githubTask(user);
        when(taskRepository.countByParentIdAndStatusCategoryNot(5L, BoardColumnCategory.DONE)).thenReturn(2L);
        when(blockedState.openBlockers(List.of(5L))).thenReturn(Map.of(5L, List.of(
                new DependencyTaskSummary(8L, "MOB-8", "API", "In Progress", BoardColumnCategory.IN_PROGRESS))));

        assertFalse(service.moveToDoneByGitHub(task, 12));

        verify(history, never()).record(any(), any(), any(), any(), any());
        verify(events).publishEvent(new TaskAutoMoveSkipped(task, 12, List.of("MOB-8"), 2L));
    }

    private ProjectBoardColumn withDoneColumn() {
        ProjectBoard board = new ProjectBoard(project);
        ProjectBoardColumn done = column(board, 13L, "Done", 2);
        when(columnRepository.findByBoardProjectIdOrderByPositionAscIdAsc(PROJECT_ID))
                .thenReturn(List.of(firstColumn, column(board, 12L, "To Do", 1), done));
        return done;
    }

    private Task githubTask(User assignee) {
        return Task.builder().id(5L).project(project).number(5).key("MOB-5").title("Login page")
                .type(TaskType.TASK).priority(TaskPriority.MEDIUM).status(firstColumn).assignee(assignee).build();
    }

    private static String docWith(String... inline) {
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[" + String.join(",", inline) + "]}]}";
    }

    private static String text(String text) {
        return "{\"type\":\"text\",\"text\":\"" + text + "\"}";
    }

    private static String mention(long userId) {
        return "{\"type\":\"mention\",\"attrs\":{\"kind\":\"user\",\"id\":\"" + userId + "\",\"label\":\"Damir\"}}";
    }

    private static ProjectBoardColumn column(ProjectBoard board, Long id, String name, int position) {
        ProjectBoardColumn column = new ProjectBoardColumn(board, name, position);
        column.setId(id);
        return column;
    }
}