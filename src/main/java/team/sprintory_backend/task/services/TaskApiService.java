package team.sprintory_backend.task.services;

import team.sprintory_backend.dependency.services.UnblockedTracker;
import team.sprintory_backend.dependency.services.BlockedStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.github.dto.PullRequestSummary;
import team.sprintory_backend.github.models.GitHubLink;
import team.sprintory_backend.github.repositories.GitHubLinkRepository;
import team.sprintory_backend.common.richtext.RichTextDocument;
import team.sprintory_backend.dependency.dto.DependencyTaskSummary;
import team.sprintory_backend.schedule.dto.ScheduleConflictDetail;
import team.sprintory_backend.schedule.exceptions.ScheduleConflictConfirmationException;
import team.sprintory_backend.schedule.services.ScheduleService;
import team.sprintory_backend.notification.events.TaskAssigned;
import team.sprintory_backend.notification.events.TaskAutoMoveSkipped;
import team.sprintory_backend.notification.events.TaskCreated;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.models.SprintScopeChange;
import team.sprintory_backend.sprint.services.SprintScopeHistoryWriter;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectBoardColumnRepository;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.strategy.ProjectBoardStrategies;
import team.sprintory_backend.task.api.TaskHistoryOrder;
import team.sprintory_backend.task.api.TaskListOrder;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.MoveTaskRequest;
import team.sprintory_backend.task.dto.ReorderBacklogRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.dto.WipWarning;
import team.sprintory_backend.task.dto.TaskHistoryEntryResponse;
import team.sprintory_backend.task.dto.UpdateTaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskHistoryField;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.task.exceptions.OpenSubtasksConfirmationRequiredException;
import team.sprintory_backend.task.exceptions.TaskDatesReadOnlyException;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.repositories.TaskSpecifications;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.HashMap;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;

/**
 * Tasks inside a project (story 9). Every action goes through {@link ProjectAccess}: reading
 * needs VIEW_WORK, changing needs EDIT_TASKS and an active workspace. Task ids are always looked
 * up inside the requested project, so an id from another project gives 404.
 */
@Service
@RequiredArgsConstructor
public class TaskApiService {

    /** One row: the neighbour right after a given rank. */
    private static final Pageable FIRST = PageRequest.of(0, 1);

    private final ProjectAccess projectAccess;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectBoardColumnRepository columnRepository;
    private final UserRepository userRepository;
    private final ProjectBoardStrategies boardStrategies;
    private final TaskStatusHistoryService statusHistory;
    private final AuditLogService auditLog;
    private final ApplicationEventPublisher events;
    private final TaskContent content;
    private final SprintScopeHistoryWriter sprintHistory;
    private final BlockedStateService blockedState;
    private final UnblockedTracker unblocked;
    private final GitHubLinkRepository githubLinks;
    private final ScheduleService schedule;
    private final team.sprintory_backend.ai.services.TaskRiskService taskRisks;

    /**
     * Creates the task with the next key ({@code MOB-42}) in the board's first column: To Do for
     * Scrum, where "in the backlog" means "in no sprint", and Backlog for Kanban. It goes last in
     * that column and last in the backlog.
     */
    @Transactional
    public TaskResponse create(User user, Long projectId, CreateTaskRequest request) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS).project();
        validateDates(request.startDate(), request.dueDate(), false);
        if (request.startDate() != null) requireDateEditing(project);
        Set<User> assignees = TaskAssignees.resolve(request.assigneeIds(), request.assigneeId(), false, id -> requireAssignee(projectId, id));
        // Check the description and its mentions before anything is written.
        RichTextDocument description = content.parseDescription(request.description());
        Set<Long> mentioned = content.newMentions(project, description, null);
        // Lock before selecting a column: a concurrent board edit could soft-delete or reorder
        // the old first column. Keep the selection and insert in the same locked transaction.
        projectRepository.incrementTaskNumber(projectId);
        if (request.startDate() != null) requireCurrentDateEditing(projectId);
        ProjectBoardColumn status = firstColumn(projectId);
        int number = projectRepository.findLastTaskNumber(projectId);
        long boardPosition = TaskRanks.last(taskRepository.findMaxBoardPosition(projectId, status.getId()));
        long backlogRank = TaskRanks.last(taskRepository.findMaxBacklogRank(projectId));

        Task task = taskRepository.save(Task.builder()
                .project(project)
                .number(number)
                .key(project.getKey() + "-" + number)
                .title(request.title().trim())
                .type(request.type() != null ? request.type() : TaskType.TASK)
                .priority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM)
                .status(status)
                .assignees(assignees)
                .estimate(request.estimate())
                .startDate(request.startDate())
                .dueDate(request.dueDate())
                .description(description == null ? null : description.json())
                .labels(TaskContent.normalizeLabels(request.labels()))
                .boardPosition(boardPosition)
                .backlogRank(backlogRank)
                .build());
        statusHistory.recordCreated(task, user);
        recordDateChange(task, TaskHistoryField.START_DATE, null, task.getStartDate(), user);
        recordDateChange(task, TaskHistoryField.DUE_DATE, null, task.getDueDate(), user);
        events.publishEvent(new TaskCreated(task, user));
        boolean firstAssignment = true;
        for (User assignee : task.orderedAssignees()) {
            events.publishEvent(new TaskAssigned(task, user, assignee, true, firstAssignment));
            firstAssignment = false;
        }
        content.publishMentions(task, user, mentioned, description);
        return TaskResponse.from(task);
    }

    /**
     * One page of the project's tasks: every given filter narrows the list, {@code q} matches the
     * title or the key, and {@code order} sorts it as the list, the board or the backlog.
     */
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public PageResponse<TaskResponse> list(User user, Long projectId, TaskSearchFilters filters,
                                           TaskListOrder order, Pageable pageable) {
        projectAccess.require(projectId, user, ProjectPermission.VIEW_WORK);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), order.sort());
        var page = taskRepository.findAll(TaskSpecifications.matching(projectId, filters), sorted);
        Map<Long, int[]> progress = progressByParentIds(page.getContent().stream()
                .map(Task::getId).toList());
        var blockers = blockedState.openBlockers(page.getContent().stream().map(Task::getId).toList());
        var pullRequests = pullRequestsOf(page.getContent().stream().map(Task::getId).toList());
        var riskLevels = page.isEmpty() ? Map.<Long, team.sprintory_backend.ai.models.InsightSeverity>of()
                : taskRisks.taskRiskLevels(user, projectId);
        return PageResponse.from(page.map(task -> {
            int[] counts = progress.getOrDefault(task.getId(), new int[]{0, 0});
            return TaskResponse.from(task).withProgress(counts[0], counts[1])
                    .withBlockers(blockers.getOrDefault(task.getId(), List.of()))
                    .withPullRequest(pullRequests.get(task.getId()))
                    .withRiskLevel(riskLevels.get(task.getId()));
        }));
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public TaskResponse get(User user, Long projectId, Long taskId) {
        projectAccess.require(projectId, user, ProjectPermission.VIEW_WORK);
        return responseWithProgress(requireTask(projectId, taskId))
                .withRiskLevel(taskRisks.taskRiskLevels(user, projectId).get(taskId));
    }

    /**
     * Partial update: a null field is unchanged, the {@code clear*} flags clear their field and
     * {@code labels: []} removes all labels. Key, project and sprint cannot change here.
     */
    @Transactional
    public TaskResponse update(User user, Long projectId, Long taskId, UpdateTaskRequest request) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS).project();
        // Date and status edits share the project lock; ordinary title edits do not.
        if (request.changesDates()) {
            validateDates(request.startDate(), request.dueDate(), request.clearDates());
            requireDateEditing(project);
        }
        if (request.statusId() != null || request.changesDates()) {
            projectRepository.lockById(projectId);
        }
        Task task = requireTask(projectId, taskId);
        if (task.getParent() != null) {
            throw new BadRequestException("Use the subtask endpoint to edit a subtask.");
        }
        requireOpenSprint(task);
        if (request.changesDates()) requireCurrentDateEditing(projectId);
        ProjectBoardColumn status = request.statusId() == null ? null : requireColumn(projectId, request.statusId());
        requireScheduleConfirmation(projectId, task, status, request);
        Set<Long> previouslyBlocked = request.statusId() != null ? unblocked.before(projectId) : Set.of();
        TaskSnapshot before = TaskSnapshot.of(task);
        // Check a new description and its newly added mentions before anything changes.
        RichTextDocument description = request.clearDescription() ? null
                : content.parseDescription(request.description());
        Set<Long> mentioned = content.newMentions(project, description, task);
        boolean changedColumn = false;

        if (request.title() != null) {
            task.setTitle(request.title().trim());
        }
        if (request.type() != null) {
            task.setType(request.type());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        if (status != null) {
            if (!status.getId().equals(task.getStatus().getId())) {
                blockedState.requireMoveConfirmation(task, status, request.confirmBlocked());
                requireCompletionConfirmation(task, status, request.confirmOpenSubtasks());
                // Last in the new column. Read the column before the task joins it, under the lock.
                long position = TaskRanks.last(taskRepository.findMaxBoardPosition(projectId, status.getId()));
                statusHistory.record(task, task.getStatus(), status, user);
                task.setStatus(status);
                changedColumn = true;
                task.setBoardPosition(position);
            }
        }
        List<User> addedAssignees = TaskAssignees.update(task, request.assigneeIds(), request.assigneeId(),
                request.clearAssignee(), id -> requireAssignee(projectId, id));
        if (request.clearEstimate()) {
            task.setEstimate(null);
        } else if (request.estimate() != null) {
            task.setEstimate(request.estimate());
        }
        if (request.clearDescription()) {
            task.setDescription(null);
        } else if (request.description() != null) {
            task.setDescription(description == null ? null : description.json());
        }
        if (request.labels() != null) {
            task.getLabels().clear();
            task.getLabels().addAll(TaskContent.normalizeLabels(request.labels()));
        }
        if (request.changesDates()) {
            LocalDate oldStart = task.getStartDate(), oldDue = task.getDueDate();
            task.setStartDate(request.clearDates() ? null : request.startDate());
            task.setDueDate(request.clearDates() ? null : request.dueDate());
            recordDateChange(task, TaskHistoryField.START_DATE, oldStart, task.getStartDate(), user);
            recordDateChange(task, TaskHistoryField.DUE_DATE, oldDue, task.getDueDate(), user);
        }
        // One history entry per field that really changed; the status move was recorded above.
        statusHistory.recordChanges(task, before, TaskSnapshot.of(task), user);
        // Flush now so the response carries the new updatedAt.
        TaskResponse saved = responseWithProgress(taskRepository.saveAndFlush(task));
        boolean firstAssignment = true;
        for (User newAssignee : addedAssignees) {
            events.publishEvent(new TaskAssigned(task, user, newAssignee, false, firstAssignment));
            firstAssignment = false;
        }
        content.publishMentions(task, user, mentioned, description);
        if (changedColumn) unblocked.after(projectId, previouslyBlocked, user);
        return changedColumn ? saved.withWipWarning(wipWarning(projectId, task.getStatus())) : saved;
    }

    /**
     * New dates that give the task a schedule conflict it does not have yet need
     * {@code confirmScheduleConflict} (docs/schedule-docs.md §5). Runs before anything changes, with
     * the category of the column the task ends up in. Clearing or re-sending the same dates never asks.
     */
    private void requireScheduleConfirmation(Long projectId, Task task, ProjectBoardColumn status,
                                             UpdateTaskRequest request) {
        if (request.startDate() == null || request.confirmScheduleConflict()
                || (request.startDate().equals(task.getStartDate()) && request.dueDate().equals(task.getDueDate()))) {
            return;
        }
        BoardColumnCategory category = (status == null ? task.getStatus() : status).getCategory();
        List<ScheduleConflictDetail> conflicts = schedule.newConflicts(projectId, task.getId(),
                request.startDate(), request.dueDate(), category);
        if (!conflicts.isEmpty()) throw new ScheduleConflictConfirmationException(conflicts);
    }

    private static void validateDates(LocalDate start, LocalDate due, boolean clear) {
        if (clear && (start != null || due != null))
            throw new BadRequestException("Dates cannot be set and cleared together.");
        if ((start == null) != (due == null))
            throw new BadRequestException("Set both dates or none.");
        if (start != null && (start.getYear() < 1 || due.getYear() > 9999))
            throw new BadRequestException("Task dates must be in years 0001 through 9999.");
        if (start != null && due.isBefore(start))
            throw new BadRequestException("Due date must be on or after start date.");
    }

    private void requireCurrentDateEditing(Long projectId) {
        if (projectRepository.findLifecycleState(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found.")) != ProjectLifecycleState.ACTIVE)
            throw new TaskDatesReadOnlyException();
    }

    private static void requireDateEditing(Project project) {
        if (project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE)
            throw new TaskDatesReadOnlyException();
    }

    private void recordDateChange(Task task, TaskHistoryField field, LocalDate before, LocalDate after, User actor) {
        if (!Objects.equals(before, after))
            statusHistory.recordChange(task, field, Objects.toString(before, null), Objects.toString(after, null), actor);
    }

    /** Soft delete: the row stays, the key is never handed out again, and every read hides it. */
    @Transactional
    public void delete(User user, Long projectId, Long taskId) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS).project();
        projectRepository.lockById(projectId);
        Task task = requireTask(projectId, taskId);
        requireOpenSprint(task);
        Set<Long> previouslyBlocked = unblocked.before(projectId);
        Instant deletedAt = Instant.now();
        if (task.getParent() == null) {
            // Only currently live children are cascade-deleted. A child deleted earlier by its
            // author retains its independent tombstone and must not be revived with the parent.
            List<Task> children = taskRepository.findByParentIdOrderByIdAsc(taskId);
            for (Task child : children) {
                child.setDeletedAt(deletedAt);
                child.setDeletedWithParentId(taskId);
            }
            taskRepository.saveAll(children);
        } else {
            task.setDeletedWithParentId(null); // explicit child deletion
            statusHistory.recordSubtaskRemoved(task.getParent(), task, user);
        }
        if (task.getParent() == null && task.getSprint() != null
                && task.getSprint().getStatus() == SprintStatus.ACTIVE) {
            sprintHistory.record(task.getSprint(), task, SprintScopeChange.Action.REMOVED, user);
        }
        task.setDeletedAt(deletedAt);
        taskRepository.save(task);
        auditLog.record(project.getWorkspace(), user, AuditAction.TASK_DELETED, AuditTarget.task(task), project);
        unblocked.after(projectId, previouslyBlocked, user);
    }

    /** Restore a deleted task; only cascade-deleted children follow their parent back. */
    @Transactional
    public TaskResponse restore(User user, Long projectId, Long taskId) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS).project();
        projectRepository.lockById(projectId);
        Long fallbackColumnId = firstColumn(projectId).getId();
        int restored = taskRepository.restoreOne(projectId, taskId, fallbackColumnId, user.getEmail());
        if (restored == 0) throw new ResourceNotFoundException("Task not found.");
        // A child cannot itself have children. If this is a parent, revive only the children
        // marked by its cascade; the query is harmless (0 affected) for an individual child.
        taskRepository.restoreCascadedChildren(projectId, taskId, fallbackColumnId, user.getEmail());
        Task task = requireTask(projectId, taskId);
        // One entry on the restored task; subtasks revived with their parent get none of their own.
        statusHistory.recordRestored(task, user);
        if (task.getParent() == null && task.getSprint() != null
                && task.getSprint().getStatus() == SprintStatus.ACTIVE) {
            sprintHistory.record(task.getSprint(), task, SprintScopeChange.Action.ADDED, user);
        }
        if (task.getParent() != null) {
            statusHistory.recordSubtaskAdded(task.getParent(), task, user);
        }
        auditLog.record(project.getWorkspace(), user, AuditAction.TASK_RESTORED,
                AuditTarget.task(task), project);
        return responseWithProgress(task);
    }

    /**
     * A drag on the board: puts the task in {@code statusId}, right after {@code afterTaskId} (or
     * first). Moves inside one column and to another column alike. Needs EDIT_TASKS.
     */
    @Transactional
    public TaskResponse moveOnBoard(User user, Long projectId, Long taskId, MoveTaskRequest request) {
        projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_TASKS);
        // One move at a time per project, so two drags cannot take the same rank.
        projectRepository.lockById(projectId);
        Task task = requireTask(projectId, taskId);
        if (task.getParent() != null) {
            throw new BadRequestException("Subtasks cannot appear as separate board cards.");
        }
        requireOpenSprint(task);
        ProjectBoardColumn target = requireColumn(projectId, request.statusId());
        blockedState.requireMoveConfirmation(task, target, request.confirmBlocked());
        requireCompletionConfirmation(task, target, request.confirmOpenSubtasks());
        Task after = requirePlaceAfter(projectId, task, request.afterTaskId());
        if (after != null && !after.getStatus().getId().equals(target.getId())) {
            throw new BadRequestException("The task to place it after must be in the target column.");
        }

        Task saved = moveTo(projectId, task, target, moving -> placeAfter(projectId, moving, target, after),
                user, AuditTarget.displayName(user));
        return responseWithProgress(saved).withWipWarning(wipWarning(projectId, target));
    }

    /**
     * A merged GitHub pull request moves a linked task or subtask to the first DONE column, a task
     * placed last (R28, docs/integrations-docs.md §4.5). Runs inside the webhook processing's
     * transaction; the caller has taken the project row lock and loaded the task after it. Moves
     * nothing, and returns false, for a task already in a DONE column. A task with open subtasks or
     * open blockers is not moved either: a person would have to confirm that move and nobody is
     * there to, so its watchers are told why ({@link TaskAutoMoveSkipped}). Subtasks have neither,
     * so they always move. WIP limits are soft and never stop it.
     *
     * @return true when the task was moved
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean moveToDoneByGitHub(Task task, int prNumber) {
        if (task.getStatus().getCategory() == BoardColumnCategory.DONE) {
            return false;
        }
        boolean subtask = task.getParent() != null;
        if (!subtask) {
            long openSubtasks = taskRepository.countByParentIdAndStatusCategoryNot(task.getId(), BoardColumnCategory.DONE);
            List<String> blockerKeys = blockedState.openBlockers(List.of(task.getId()))
                    .getOrDefault(task.getId(), List.of()).stream().map(DependencyTaskSummary::key).toList();
            if (openSubtasks > 0 || !blockerKeys.isEmpty()) {
                events.publishEvent(new TaskAutoMoveSkipped(task, prNumber, blockerKeys, openSubtasks));
                return false;
            }
        }
        Long projectId = task.getProject().getId();
        ProjectBoardColumn done = columnRepository.findByBoardProjectIdOrderByPositionAscIdAsc(projectId).stream()
                .filter(column -> column.getCategory() == BoardColumnCategory.DONE)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("A board always keeps a DONE column."));
        User assignee = task.getAssignees().size() == 1 ? task.getAssignee() : null;
        String actorName = "GitHub (PR #" + prNumber + ")"
                + (assignee == null ? "" : " - " + AuditTarget.displayName(assignee));
        // The column's last rank is read while the task is still in its old column. Subtasks are
        // not board cards, so they keep their position.
        moveTo(projectId, task, done, moving -> {
            if (!subtask) {
                moving.setBoardPosition(TaskRanks.last(taskRepository.findMaxBoardPosition(projectId, done.getId())));
            }
        }, assignee, actorName);
        return true;
    }

    /**
     * What every board move shares, a drag or a move by GitHub: the history entry and the watchers'
     * notification ({@code statusHistory.record}), the new column, and telling assignees whose tasks
     * it unblocked. The caller holds the project row lock and has made its checks; {@code place}
     * sets the board position and runs while the task is still in its old column.
     */
    private Task moveTo(Long projectId, Task task, ProjectBoardColumn target, Consumer<Task> place,
                        User actor, String actorName) {
        Set<Long> previouslyBlocked = unblocked.before(projectId);
        place.accept(task);
        statusHistory.record(task, task.getStatus(), target, actor, actorName);
        task.setStatus(target);
        Task saved = taskRepository.saveAndFlush(task);
        unblocked.after(projectId, previouslyBlocked, actor);
        return saved;
    }

    /** The drag's position: right after {@code after} in the target column (or first). */
    private void placeAfter(Long projectId, Task task, ProjectBoardColumn target, Task after) {
        Long previous = (after == null) ? null : after.getBoardPosition();
        Long next = taskRepository.findNextInColumn(projectId, target.getId(), task.getId(),
                        previous == null ? Long.MIN_VALUE : previous, FIRST).stream()
                .findFirst().map(Task::getBoardPosition).orElse(null);
        Long position = TaskRanks.between(previous, next);
        if (position != null) {
            task.setBoardPosition(position);
        } else {
            renumber(taskRepository.findColumnInBoardOrder(projectId, target.getId()), task, after,
                    Task::setBoardPosition);
        }
    }

    /**
     * A drag in the Scrum product backlog (R13): puts the task right after {@code afterTaskId}, or
     * first. Needs MANAGE_BACKLOG. Kanban has no backlog to reorder: its "Backlog" is a column.
     */
    @Transactional
    public TaskResponse moveInBacklog(User user, Long projectId, Long taskId, ReorderBacklogRequest request) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_BACKLOG).project();
        if (!boardStrategies.forTemplate(project.getTemplate()).backlogEnabled()) {
            throw new BadRequestException("This project has no backlog to reorder; move the task on the board.");
        }
        projectRepository.lockById(projectId);
        Task task = requireTask(projectId, taskId);
        if (task.getParent() != null) {
            throw new BadRequestException("Subtasks cannot be reordered in the product backlog.");
        }
        requireOpenSprint(task);
        Task after = requirePlaceAfter(projectId, task, request.afterTaskId());

        Long previous = (after == null) ? null : after.getBacklogRank();
        Long next = taskRepository.findNextInBacklog(projectId, taskId,
                        previous == null ? Long.MIN_VALUE : previous, FIRST).stream()
                .findFirst().map(Task::getBacklogRank).orElse(null);
        Long rank = TaskRanks.between(previous, next);

        if (rank != null) {
            task.setBacklogRank(rank);
        } else {
            renumber(taskRepository.findProjectInBacklogOrder(projectId), task, after, Task::setBacklogRank);
        }
        return responseWithProgress(taskRepository.saveAndFlush(task));
    }

    /**
     * No room between two neighbours: renumbers the whole list {@code GAP} apart, with
     * {@code moving} placed right after {@code after} (or first).
     */
    private static void renumber(List<Task> ordered, Task moving, Task after, ObjLongConsumer<Task> setRank) {
        List<Task> tasks = new ArrayList<>(ordered);
        tasks.remove(moving);
        tasks.add(after == null ? 0 : tasks.indexOf(after) + 1, moving);
        for (int i = 0; i < tasks.size(); i++) {
            setRank.accept(tasks.get(i), (i + 1) * TaskRanks.GAP);
        }
    }

    /** The neighbour to place a task after: another task of this project, or null for "first". */
    private Task requirePlaceAfter(Long projectId, Task moving, Long afterTaskId) {
        if (afterTaskId == null) {
            return null;
        }
        if (afterTaskId.equals(moving.getId())) {
            throw new BadRequestException("A task cannot be placed after itself.");
        }
        Task after = taskRepository.findByIdAndProjectId(afterTaskId, projectId)
                .orElseThrow(() -> new BadRequestException("The task to place it after is not in this project."));
        if (after.getParent() != null) {
            throw new BadRequestException("A subtask cannot be used to position a board card.");
        }
        return after;
    }

    /** One page of the task's activity feed, oldest first (docs/task-history-docs.md §2). */
    @Transactional(readOnly = true)
    public PageResponse<TaskHistoryEntryResponse> history(User user, Long projectId, Long taskId,
                                                          TaskHistoryOrder order, Pageable pageable) {
        return statusHistory.list(user, projectId, taskId, order, pageable);
    }

    private WipWarning wipWarning(Long projectId, ProjectBoardColumn column) {
        if (column.getWipLimit() == null) return null;
        long count = taskRepository.countByProjectIdAndStatusIdAndParentIsNull(projectId, column.getId());
        return count > column.getWipLimit()
                ? new WipWarning(column.getId(), count, column.getWipLimit(),
                        "WIP limit exceeded; the task was moved successfully.") : null;
    }

    private ProjectBoardColumn requireColumn(Long projectId, Long statusId) {
        return columnRepository.findByIdAndBoardProjectId(statusId, projectId)
                .orElseThrow(() -> new BadRequestException("The status must be a column of this project's board."));
    }

    /** Only a real transition to DONE needs confirmation, not a within-DONE reorder. */
    private void requireCompletionConfirmation(Task task, ProjectBoardColumn target, boolean confirmed) {
        if (task.getParent() != null || target.getCategory() != BoardColumnCategory.DONE
                || task.getStatus().getCategory() == BoardColumnCategory.DONE || confirmed) return;
        long open = taskRepository.countByParentIdAndStatusCategoryNot(task.getId(), BoardColumnCategory.DONE);
        if (open > 0) throw new OpenSubtasksConfirmationRequiredException(open);
    }

    private TaskResponse responseWithProgress(Task task) {
        TaskResponse response = TaskResponse.from(task)
                .withPullRequest(pullRequestsOf(List.of(task.getId())).get(task.getId()));
        if (task.getParent() != null) return response;
        Map<Long, int[]> progress = progressByParentIds(List.of(task.getId()));
        int[] counts = progress.getOrDefault(task.getId(), new int[]{0, 0});
        return response.withProgress(counts[0], counts[1]).withBlockers(
                blockedState.openBlockers(List.of(task.getId())).getOrDefault(task.getId(), List.of()));
    }

    /** The board badge of each task that has a pull request link (R28), in one query. */
    private Map<Long, PullRequestSummary> pullRequestsOf(List<Long> taskIds) {
        if (taskIds.isEmpty()) return Map.of();
        Map<Long, PullRequestSummary> result = new HashMap<>();
        for (GitHubLink link : githubLinks.findLatestPullRequests(taskIds)) {
            result.put(link.getTask().getId(), PullRequestSummary.of(link));
        }
        return result;
    }

    private Map<Long, int[]> progressByParentIds(List<Long> parentIds) {
        if (parentIds.isEmpty()) return Map.of();
        Map<Long, int[]> result = new HashMap<>();
        for (Object[] row : taskRepository.findSubtaskProgress(parentIds)) {
            result.put(((Number) row[0]).longValue(), new int[]{
                    ((Number) row[1]).intValue(), ((Number) row[2]).intValue()});
        }
        return result;
    }

    /**
     * A task of an ended sprint, and every subtask of one, is read-only: closing froze the sprint's numbers
     * (docs/sprints-docs.md, "Ended sprints"). Comments, attachments and time logging stay allowed.
     */
    static void requireOpenSprint(Task task) {
        Task top = task.getParent() == null ? task : task.getParent();
        if (top.getSprint() != null && top.getSprint().getStatus().isEnded()) {
            throw new SprintConflictException("Tasks of an ended sprint can't be changed.");
        }
    }

    /** Missing, deleted and other projects' tasks all give the same 404. */
    private Task requireTask(Long projectId, Long taskId) {
        return taskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    /** Only members of this project can be assigned (story 9). */
    private User requireAssignee(Long projectId, Long userId) {
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new BadRequestException("The assignee must be a member of this project.");
        }
        return userRepository.getReferenceById(userId);
    }

    /** Every project gets its columns at creation (R06), so a missing one is a server bug. */
    private ProjectBoardColumn firstColumn(Long projectId) {
        return columnRepository.findByBoardProjectIdOrderByPositionAscIdAsc(projectId).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Project " + projectId + " has no board columns."));
    }

}
