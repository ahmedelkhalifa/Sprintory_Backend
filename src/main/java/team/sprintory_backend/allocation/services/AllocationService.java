package team.sprintory_backend.allocation.services;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.allocation.dto.AllocationListResponse;
import team.sprintory_backend.allocation.dto.AllocationLoadResponse;
import team.sprintory_backend.allocation.dto.AllocationRequest;
import team.sprintory_backend.allocation.dto.AllocationResponse;
import team.sprintory_backend.allocation.dto.AllocationSaveResponse;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.dto.AllocationUpdateRequest;
import team.sprintory_backend.allocation.dto.AllocationWarning;
import team.sprintory_backend.allocation.dto.TaskAllocationsResponse;
import team.sprintory_backend.allocation.dto.TeamCapacitySummaryResponse;
import team.sprintory_backend.allocation.exceptions.AllocationConflictException;
import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.allocation.services.AllocationLoad.Span;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.notification.events.AllocationChanged;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Allocations (R20, docs/allocations-docs.md). Writes need {@code ALLOCATION_MANAGE} and take the
 * project row lock, which serializes the overlap check: there is no database constraint behind it.
 * Reads show everyone's allocations ({@code ALLOCATION_VIEW_ALL} or {@code ALLOCATION_MANAGE}) or
 * only the caller's ({@code ALLOCATION_VIEW_OWN}).
 */
@Service
@RequiredArgsConstructor
public class AllocationService {

    static final String PROJECT_NOT_FOUND = "Project not found.";
    static final String NOT_FOUND = "Allocation not found.";
    static final String TASK_NOT_FOUND = "Task not found.";
    static final String NOT_ALLOCATABLE = "Only project members with a role other than Viewer can be allocated.";
    static final String TASK_NOT_ALLOCATABLE = "Only live tasks of this project can be allocated.";
    static final String SUBTASK = "Subtasks cannot be allocated. Allocate the parent task.";
    static final String END_BEFORE_START = "The end date must be on or after the start date.";

    /** One person's allocations: by start date, project allocations before task allocations, then id. */
    private static final Comparator<Allocation> ORDER = Comparator.comparing(Allocation::getStartDate)
            .thenComparing(Allocation::isTaskAllocation)
            .thenComparing(Allocation::getId);

    private static final Comparator<User> BY_NAME = Comparator
            .comparing((User user) -> AuditTarget.displayName(user).toLowerCase(Locale.ROOT))
            .thenComparing(User::getId);

    private final AllocationRepository allocations;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final ProjectRepository projects;
    private final ProjectAccess access;
    private final AuditLogService audit;
    private final ApplicationEventPublisher events;
    private final WorkloadService workload;

    /** §3.1: one row per member who can be allocated, or only the caller's row. */
    @Transactional(readOnly = true)
    public AllocationListResponse list(User actor, Long projectId) {
        ProjectAccessResult checked = readable(actor, projectId, PROJECT_NOT_FOUND);
        AllocationScope scope = scopeOf(checked);
        LocalDate today = LocalDate.now();
        List<AllocationListResponse.Person> people;
        if (scope == AllocationScope.OWN) {
            people = List.of(person(UserRef.of(actor),
                    allocations.findLiveByProjectIdAndUserId(projectId, actor.getId()), today));
        } else {
            Map<Long, List<Allocation>> byUser = allocations.findLiveByProjectId(projectId).stream()
                    .collect(Collectors.groupingBy(allocation -> allocation.getUser().getId()));
            people = members.findAllWithUserAndRolesByProjectId(projectId).stream()
                    .filter(AllocationService::allocatable)
                    .map(ProjectMember::getUser)
                    .sorted(BY_NAME)
                    .map(user -> person(UserRef.of(user), byUser.getOrDefault(user.getId(), List.of()), today))
                    .toList();
        }
        return new AllocationListResponse(scope, canManage(checked), today, people);
    }

    /** §3.6: the allocations of a live top-level task, or only the caller's. */
    @Transactional(readOnly = true)
    public TaskAllocationsResponse listForTask(User actor, Long taskId) {
        Long projectId = tasks.findProjectIdById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException(TASK_NOT_FOUND));
        ProjectAccessResult checked = readable(actor, projectId, TASK_NOT_FOUND);
        AllocationScope scope = scopeOf(checked);
        Task task = tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(TASK_NOT_FOUND));
        if (task.getParent() != null) {
            throw new BadRequestException(SUBTASK);
        }
        List<AllocationResponse> list = allocations.findByTaskId(taskId).stream()
                .filter(allocation -> scope == AllocationScope.ALL || allocation.getUser().getId().equals(actor.getId()))
                .map(AllocationResponse::of)
                .toList();
        return new TaskAllocationsResponse(scope, canManage(checked), list);
    }

    /** §3.7: this week (Monday to Sunday of the server's date) for the Overview card. */
    @Transactional(readOnly = true)
    public TeamCapacitySummaryResponse summary(User actor, Long projectId) {
        ProjectAccessResult checked = readable(actor, projectId, PROJECT_NOT_FOUND);
        AllocationScope scope = scopeOf(checked);
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        WorkloadService.Card workloadCard = workload.card(checked, actor, today);
        LocalDate weekEnd = weekStart.plusDays(6);
        if (scope == AllocationScope.OWN) {
            List<Span> mine = spans(allocations.findLiveByProjectIdAndUserId(projectId, actor.getId()), false, null);
            int peak = AllocationLoad.peak(mine, List.of(), weekStart, weekEnd).thisProject();
            return new TeamCapacitySummaryResponse(scope, canManage(checked), weekStart, weekEnd, null, peak,
                    workloadCard.scope(), workloadCard.overallocatedCount(), workloadCard.topLoadedThisWeek(), workloadCard.myPeak());
        }
        Set<Long> allocatedIds = allocations.findLiveByProjectId(projectId).stream()
                .filter(allocation -> !allocation.isTaskAllocation() && overlaps(allocation, weekStart, weekEnd))
                .map(allocation -> allocation.getUser().getId())
                .collect(Collectors.toSet());
        int allocated = (int) members.findAllWithUserAndRolesByProjectId(projectId).stream()
                .filter(AllocationService::allocatable)
                .filter(member -> allocatedIds.contains(member.getUser().getId()))
                .count();
        return new TeamCapacitySummaryResponse(scope, canManage(checked), weekStart, weekEnd, allocated, null,
                workloadCard.scope(), workloadCard.overallocatedCount(), workloadCard.topLoadedThisWeek(), workloadCard.myPeak());
    }

    /** §3.2. */
    @Transactional
    public AllocationSaveResponse create(User actor, Long projectId, AllocationRequest request) {
        ProjectAccessResult checked = writable(actor, projectId, PROJECT_NOT_FOUND);
        requireDates(request.startDate(), request.endDate());
        User person = allocatablePerson(projectId, request.userId());
        Task task = request.taskId() == null ? null : allocatableTask(projectId, request.taskId());
        requireNoOverlap(allocations.findLiveByProjectIdAndUserId(projectId, person.getId()), person, task,
                request.startDate(), request.endDate(), null);

        Project project = checked.project();
        Allocation allocation = allocations.save(new Allocation(project, person, task, request.percent(),
                request.startDate(), request.endDate(), request.note()));
        List<AuditChange> changes = new ArrayList<>();
        if (task != null) {
            changes.add(AuditChange.of("task", null, taskLabel(task)));
        }
        changes.add(AuditChange.of("percent", null, String.valueOf(allocation.getPercent())));
        changes.add(AuditChange.of("startDate", null, allocation.getStartDate().toString()));
        if (allocation.getEndDate() != null) {
            changes.add(AuditChange.of("endDate", null, allocation.getEndDate().toString()));
        }
        if (allocation.getNote() != null) {
            changes.add(AuditChange.of("note", null, allocation.getNote()));
        }
        audit.record(project.getWorkspace(), actor, AuditAction.ALLOCATION_CREATED, AuditTarget.user(person),
                project, changes.toArray(AuditChange[]::new));
        events.publishEvent(new AllocationChanged(AllocationChanged.Kind.ADDED, allocation, actor));
        return new AllocationSaveResponse(AllocationResponse.of(allocation), savedWarnings(projectId, person.getId(),
                new Period(allocation.getStartDate(), allocation.getEndDate())));
    }

    /** §3.3: replaces percent, dates and note; no audit entry when nothing changed. */
    @Transactional
    public AllocationSaveResponse update(User actor, Long allocationId, AllocationUpdateRequest request) {
        Long projectId = allocations.findProjectIdById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        ProjectAccessResult checked = writable(actor, projectId, NOT_FOUND);
        Allocation allocation = allocations.findById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        requireDates(request.startDate(), request.endDate());
        requireNoOverlap(allocations.findLiveByProjectIdAndUserId(projectId, allocation.getUser().getId()),
                allocation.getUser(), allocation.getTask(), request.startDate(), request.endDate(), allocationId);
        Period checkedPeriod = warningPeriod(allocation, request.startDate(), request.endDate());

        List<AuditChange> changes = new ArrayList<>();
        if (!request.percent().equals(allocation.getPercent())) {
            changes.add(AuditChange.of("percent", String.valueOf(allocation.getPercent()),
                    String.valueOf(request.percent())));
        }
        if (!request.startDate().equals(allocation.getStartDate())) {
            changes.add(AuditChange.of("startDate", allocation.getStartDate().toString(),
                    request.startDate().toString()));
        }
        if (!Objects.equals(request.endDate(), allocation.getEndDate())) {
            changes.add(AuditChange.of("endDate", text(allocation.getEndDate()), text(request.endDate())));
        }
        if (!Objects.equals(request.note(), allocation.getNote())) {
            changes.add(AuditChange.of("note", allocation.getNote(), request.note()));
        }
        if (!changes.isEmpty()) {
            allocation.setPercent(request.percent());
            allocation.setStartDate(request.startDate());
            allocation.setEndDate(request.endDate());
            allocation.setNote(request.note());
            if (allocation.isTaskAllocation()) {
                String task = taskLabel(allocation.getTask());
                changes.add(0, AuditChange.of("task", task, task));
            }
            Project project = checked.project();
            audit.record(project.getWorkspace(), actor, AuditAction.ALLOCATION_UPDATED,
                    AuditTarget.user(allocation.getUser()), project, changes.toArray(AuditChange[]::new));
            events.publishEvent(new AllocationChanged(AllocationChanged.Kind.CHANGED, allocation, actor));
        }
        return new AllocationSaveResponse(AllocationResponse.of(allocation),
                savedWarnings(projectId, allocation.getUser().getId(), checkedPeriod));
    }

    /** §3.4: a soft delete. */
    @Transactional
    public void delete(User actor, Long allocationId) {
        Long projectId = allocations.findProjectIdById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        ProjectAccessResult checked = writable(actor, projectId, NOT_FOUND);
        Allocation allocation = allocations.findById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        allocation.setDeletedAt(Instant.now());

        List<AuditChange> changes = new ArrayList<>();
        if (allocation.isTaskAllocation()) {
            changes.add(AuditChange.of("task", taskLabel(allocation.getTask()), null));
        }
        changes.add(AuditChange.of("percent", String.valueOf(allocation.getPercent()), null));
        changes.add(AuditChange.of("startDate", allocation.getStartDate().toString(), null));
        if (allocation.getEndDate() != null) {
            changes.add(AuditChange.of("endDate", allocation.getEndDate().toString(), null));
        }
        Project project = checked.project();
        audit.record(project.getWorkspace(), actor, AuditAction.ALLOCATION_DELETED,
                AuditTarget.user(allocation.getUser()), project, changes.toArray(AuditChange[]::new));
        events.publishEvent(new AllocationChanged(AllocationChanged.Kind.REMOVED, allocation, actor));
    }

    /**
     * §3.5: the person's load as if the planned allocation were saved, for the dialog. Changes
     * nothing, so it is allowed in read-only states too. {@code excludedId} is the allocation being
     * edited, replaced by the planned values; an id that is not one of the person's live
     * allocations in this project is ignored.
     */
    @Transactional(readOnly = true)
    public AllocationLoadResponse load(User actor, Long projectId, Long userId, LocalDate start, LocalDate end,
                                       Integer percent, Long taskId, Long excludedId) {
        ProjectAccessResult checked = access.require(projectId, actor, ProjectPermission.ALLOCATION_MANAGE);
        required(userId, "userId");
        required(start, "startDate");
        required(percent, "percent");
        if (percent < 1 || percent > 100) {
            throw new BadRequestException("'percent' must be between 1 and 100.");
        }
        requireDates(start, end);
        allocatablePerson(projectId, userId);
        Task task = taskId == null ? null : allocatableTask(projectId, taskId);

        List<Allocation> here = allocations.findLiveByProjectIdAndUserId(projectId, userId);
        Allocation edited = here.stream().filter(allocation -> allocation.getId().equals(excludedId))
                .findFirst().orElse(null);
        List<Span> projectSpans = spans(here, false, edited);
        List<Span> taskSpans = spans(here, true, edited);
        (task == null ? projectSpans : taskSpans).add(new Span(start, end, percent));
        List<Span> others = allocations.findInOtherProjects(userId, checked.project().getWorkspace().getId(),
                        projectId, ProjectLifecycleState.ACTIVE, start).stream()
                .map(AllocationService::span)
                .toList();

        AllocationLoad.Peak peak = AllocationLoad.peak(projectSpans, others, start, end);
        Period period = warningPeriod(edited, start, end);
        return new AllocationLoadResponse(userId, start, end, peak.date(), peak.thisProject(), peak.otherProjects(),
                peak.total(), AllocationLoad.taskFit(projectSpans, taskSpans, period.from(), period.to()));
    }

    /** A project member who holds {@code ALLOCATION_VIEW_OWN}; anyone else gives the same 400. */
    private User allocatablePerson(Long projectId, Long userId) {
        return members.findWithRolesByProjectIdAndUserId(projectId, userId)
                .filter(AllocationService::allocatable)
                .map(ProjectMember::getUser)
                .orElseThrow(() -> new BadRequestException(NOT_ALLOCATABLE));
    }

    /**
     * The person's task-share warnings after a save (§4.2). The query flushes the save first, so
     * it sees the new values.
     */
    private List<AllocationWarning> savedWarnings(Long projectId, Long userId, Period period) {
        List<Allocation> here = allocations.findLiveByProjectIdAndUserId(projectId, userId);
        return AllocationLoad.taskFit(spans(here, false, null), spans(here, true, null), period.from(), period.to());
    }

    /** The days whose task shares are checked; {@code to} null = open-ended. */
    private record Period(LocalDate from, LocalDate to) {
    }

    /**
     * The new period; for an edited project allocation its old and new period together, so
     * shortening or lowering it under its task allocations is reported (§3.3).
     */
    private static Period warningPeriod(Allocation before, LocalDate start, LocalDate end) {
        if (before == null || before.isTaskAllocation()) {
            return new Period(start, end);
        }
        LocalDate from = before.getStartDate().isBefore(start) ? before.getStartDate() : start;
        LocalDate to = before.getEndDate() == null || end == null ? null
                : before.getEndDate().isAfter(end) ? before.getEndDate() : end;
        return new Period(from, to);
    }

    /** One kind of the person's allocations (project or task) as spans, without {@code excluded}. */
    private static List<Span> spans(List<Allocation> list, boolean taskAllocations, Allocation excluded) {
        List<Span> spans = new ArrayList<>();
        for (Allocation allocation : list) {
            if (allocation.isTaskAllocation() == taskAllocations && allocation != excluded) {
                spans.add(span(allocation));
            }
        }
        return spans;
    }

    private static Span span(Allocation allocation) {
        return new Span(allocation.getStartDate(), allocation.getEndDate(), allocation.getPercent());
    }

    private static void required(Object value, String name) {
        if (value == null) {
            throw new BadRequestException("'" + name + "' is required.");
        }
    }

    /** A live top-level task of the project. */
    private Task allocatableTask(Long projectId, Long taskId) {
        Task task = tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new BadRequestException(TASK_NOT_ALLOCATABLE));
        if (task.getParent() != null) {
            throw new BadRequestException(SUBTASK);
        }
        return task;
    }

    /**
     * 409 when another allocation of the person with the same target (the project, or the same
     * task) overlaps the period. Callers hold the project lock, so the list cannot change meanwhile.
     */
    private static void requireNoOverlap(List<Allocation> existing, User person, Task task,
                                         LocalDate start, LocalDate end, Long excludedId) {
        Long taskId = task == null ? null : task.getId();
        for (Allocation other : existing) {
            Long otherTaskId = other.isTaskAllocation() ? other.getTask().getId() : null;
            if (!other.getId().equals(excludedId) && Objects.equals(otherTaskId, taskId)
                    && overlaps(other, start, end)) {
                throw AllocationConflictException.overlap(AuditTarget.displayName(person), other.getPercent(),
                        task == null ? "this project" : task.getKey(), other.getStartDate().toString(),
                        text(other.getEndDate()));
            }
        }
    }

    private static void requireDates(LocalDate start, LocalDate end) {
        if (end != null && end.isBefore(start)) {
            throw new BadRequestException(END_BEFORE_START);
        }
    }

    /** Both bounds inclusive; a null end is open. Periods that only touch do not overlap. */
    private static boolean overlaps(Allocation allocation, LocalDate start, LocalDate end) {
        return (allocation.getEndDate() == null || !allocation.getEndDate().isBefore(start))
                && (end == null || !allocation.getStartDate().isAfter(end));
    }

    private static AllocationListResponse.Person person(UserRef user, List<Allocation> list, LocalDate today) {
        List<Allocation> sorted = list.stream().sorted(ORDER).toList();
        AllocationResponse current = sorted.stream()
                .filter(allocation -> !allocation.isTaskAllocation() && overlaps(allocation, today, today))
                .findFirst()
                .map(AllocationResponse::of)
                .orElse(null);
        return new AllocationListResponse.Person(user, current, sorted.stream().map(AllocationResponse::of).toList());
    }

    /** Holds {@code ALLOCATION_VIEW_OWN}: every role but Viewer. */
    private static boolean allocatable(ProjectMember member) {
        return ProjectRole.permissionsOf(member.getRoles()).contains(ProjectPermission.ALLOCATION_VIEW_OWN);
    }

    /** "MOB-42 Fix login", as audit entries name a task. */
    private static String taskLabel(Task task) {
        return task.getKey() + " " + task.getTitle();
    }

    private static String text(LocalDate date) {
        return date == null ? null : date.toString();
    }

    private static AllocationScope scopeOf(ProjectAccessResult checked) {
        if (checked.can(ProjectPermission.ALLOCATION_VIEW_ALL) || checked.can(ProjectPermission.ALLOCATION_MANAGE)) {
            return AllocationScope.ALL;
        }
        if (checked.can(ProjectPermission.ALLOCATION_VIEW_OWN)) {
            return AllocationScope.OWN;
        }
        throw new AccessDeniedException("Project permission required: " + ProjectPermission.ALLOCATION_VIEW_OWN);
    }

    /** {@code ALLOCATION_MANAGE}, an active workspace and an {@code ACTIVE} project. */
    private static boolean canManage(ProjectAccessResult checked) {
        return checked.can(ProjectPermission.ALLOCATION_MANAGE)
                && !checked.workspaceMember().getWorkspace().isArchived()
                && checked.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
    }

    /** Visible project; one the caller cannot see gives the resource's own 404. */
    private ProjectAccessResult readable(User actor, Long projectId, String notFoundMessage) {
        try {
            return access.requireVisible(projectId, actor);
        } catch (ResourceNotFoundException e) {
            throw new ResourceNotFoundException(notFoundMessage);
        }
    }

    /**
     * {@code ALLOCATION_MANAGE} (403), an active workspace (409 {@code WORKSPACE_ARCHIVED}) and an
     * active project (409 {@code CONFLICT}), then the project row lock. A project the caller
     * cannot see gives the resource's own 404.
     */
    private ProjectAccessResult writable(User actor, Long projectId, String notFoundMessage) {
        ProjectAccessResult checked;
        try {
            checked = access.requireActive(projectId, actor, ProjectPermission.ALLOCATION_MANAGE);
        } catch (ResourceNotFoundException e) {
            throw new ResourceNotFoundException(notFoundMessage);
        }
        if (checked.project().getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            throw AllocationConflictException.readOnlyProject();
        }
        projects.lockById(projectId);
        return checked;
    }
}
