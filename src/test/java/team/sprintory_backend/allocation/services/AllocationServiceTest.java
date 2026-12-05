package team.sprintory_backend.allocation.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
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
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.notification.events.AllocationChanged;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/** The allocation rules of docs/allocations-docs.md §3.1–3.4 and §3.6. */
class AllocationServiceTest {

    private AllocationRepository allocations;
    private ProjectMemberRepository members;
    private TaskRepository tasks;
    private ProjectRepository projects;
    private ProjectAccess access;
    private AuditLogService audit;
    private ApplicationEventPublisher events;
    private AllocationService service;

    private Workspace workspace;
    private Project project;
    private User actor;
    private User damir;
    private User amir;
    private User viewer;
    private Task task;

    @BeforeEach
    void setUp() {
        allocations = mock(AllocationRepository.class);
        members = mock(ProjectMemberRepository.class);
        tasks = mock(TaskRepository.class);
        projects = mock(ProjectRepository.class);
        access = mock(ProjectAccess.class);
        audit = mock(AuditLogService.class);
        events = mock(ApplicationEventPublisher.class);
        service = new AllocationService(allocations, members, tasks, projects, access, audit, events,
                new WorkloadService(allocations, members, tasks, access));

        workspace = Workspace.builder().id(1L).name("Acme").slug("acme").build();
        project = Project.builder().id(10L).workspace(workspace).name("Mobile").key("MOB")
                .template(ProjectTemplate.SCRUM).build();
        actor = user(9L, "Linus", "Torvalds");
        damir = user(7L, "Damir", "Gabaidullin");
        amir = user(8L, "Amir", "Rahimi");
        viewer = user(12L, "Vera", "Viewer");
        task = Task.builder().id(50L).project(project).key("MOB-42").title("Fix login").build();
        when(allocations.save(any(Allocation.class))).thenAnswer(inv -> {
            Allocation saved = inv.getArgument(0);
            saved.setId(31L);
            return saved;
        });
    }

    private static User user(long id, String first, String last) {
        return User.builder().id(id).firstName(first).lastName(last).email(first.toLowerCase() + "@test.invalid").build();
    }

    private static LocalDate jan(int day) {
        return LocalDate.of(2027, 1, day);
    }

    private ProjectAccessResult accessWith(User caller, Set<ProjectPermission> permissions) {
        WorkspaceMember member = WorkspaceMember.builder().workspace(workspace).user(caller).build();
        return new ProjectAccessResult(project, member, null, permissions);
    }

    private ProjectAccessResult accessAs(User caller, ProjectRole role) {
        return new ProjectAccessResult(project, WorkspaceMember.builder().workspace(workspace).user(caller).build(),
                member(caller, role), ProjectRole.permissionsOf(List.of(role)));
    }

    private ProjectMember member(User user, ProjectRole role) {
        return ProjectMember.builder().project(project).user(user).roles(new HashSet<>(Set.of(role))).build();
    }

    private Allocation allocation(long id, User user, Task on, int percent, LocalDate start, LocalDate end) {
        Allocation allocation = new Allocation(project, user, on, percent, start, end, null);
        allocation.setId(id);
        return allocation;
    }

    /** The Project Manager may write in project 10. */
    private void writableAsManager() {
        when(access.requireActive(10L, actor, ProjectPermission.ALLOCATION_MANAGE))
                .thenReturn(accessAs(actor, ProjectRole.PROJECT_MANAGER));
    }

    /** Damir is a Developer in project 10 and already has {@code existing} there. */
    private void damirIsAllocatable(Allocation... existing) {
        when(members.findWithRolesByProjectIdAndUserId(10L, 7L)).thenReturn(Optional.of(member(damir, ProjectRole.MEMBER)));
        when(allocations.findLiveByProjectIdAndUserId(10L, 7L)).thenReturn(List.of(existing));
    }

    // --- reading (§3.1, §3.6) ---

    @Test
    void theManagerSeesOneRowPerAllocatableMemberWithTheCurrentProjectAllocation() {
        when(access.requireVisible(10L, actor)).thenReturn(accessAs(actor, ProjectRole.PROJECT_MANAGER));
        when(members.findAllWithUserAndRolesByProjectId(10L)).thenReturn(List.of(member(damir, ProjectRole.MEMBER),
                member(viewer, ProjectRole.VIEWER), member(actor, ProjectRole.PROJECT_MANAGER),
                member(amir, ProjectRole.SCRUM_MASTER)));
        LocalDate today = LocalDate.now();
        Allocation past = allocation(30L, damir, null, 50, today.minusDays(40), today.minusDays(20));
        Allocation current = allocation(31L, damir, null, 60, today.minusDays(5), null);
        Allocation onTask = allocation(32L, damir, task, 25, today.minusDays(5), today.plusDays(5));
        when(allocations.findLiveByProjectId(10L)).thenReturn(List.of(onTask, current, past));

        AllocationListResponse list = service.list(actor, 10L);

        assertEquals(AllocationScope.ALL, list.scope());
        assertTrue(list.canManage());
        assertEquals(List.of("Amir Rahimi", "Damir Gabaidullin", "Linus Torvalds"),
                list.people().stream().map(person -> person.user().name()).toList(), "by name, no Viewer");
        AllocationListResponse.Person row = list.people().get(1);
        assertEquals(31L, row.current().id());
        assertEquals(List.of(30L, 31L, 32L), row.allocations().stream().map(AllocationResponse::id).toList(),
                "by start date, the project allocation before the task allocation");
        assertNull(list.people().get(0).current(), "Amir has no allocation");
        assertTrue(list.people().get(0).allocations().isEmpty());
    }

    @Test
    void aDeveloperSeesOnlyTheirOwnAllocationsReadOnly() {
        when(access.requireVisible(10L, damir)).thenReturn(accessAs(damir, ProjectRole.MEMBER));
        when(allocations.findLiveByProjectIdAndUserId(10L, 7L))
                .thenReturn(List.of(allocation(31L, damir, null, 60, jan(5), jan(30))));

        AllocationListResponse list = service.list(damir, 10L);

        assertEquals(AllocationScope.OWN, list.scope());
        assertFalse(list.canManage());
        assertEquals(1, list.people().size());
        assertEquals("Damir Gabaidullin", list.people().get(0).user().name());
        verify(allocations, never()).findLiveByProjectId(any());
    }

    @Test
    void aWorkspaceAdminOutsideTheProjectSeesEveryoneAndMayManage() {
        when(access.requireVisible(10L, actor)).thenReturn(accessWith(actor, ProjectPermission.WORKSPACE_ADMIN));
        when(members.findAllWithUserAndRolesByProjectId(10L)).thenReturn(List.of());
        when(allocations.findLiveByProjectId(10L)).thenReturn(List.of());

        AllocationListResponse list = service.list(actor, 10L);

        assertEquals(AllocationScope.ALL, list.scope());
        assertTrue(list.canManage());
    }

    @Test
    void aViewerSeesNoAllocations() {
        when(access.requireVisible(10L, viewer)).thenReturn(accessAs(viewer, ProjectRole.VIEWER));

        assertThrows(AccessDeniedException.class, () -> service.list(viewer, 10L));
    }

    @Test
    void aDeveloperSeesOnlyTheirOwnAllocationsOnATask() {
        when(tasks.findProjectIdById(50L)).thenReturn(Optional.of(10L));
        when(access.requireVisible(10L, damir)).thenReturn(accessAs(damir, ProjectRole.MEMBER));
        when(tasks.findByIdAndProjectId(50L, 10L)).thenReturn(Optional.of(task));
        when(allocations.findByTaskId(50L)).thenReturn(List.of(allocation(31L, damir, task, 25, jan(5), jan(9)),
                allocation(32L, amir, task, 50, jan(5), jan(9))));

        TaskAllocationsResponse list = service.listForTask(damir, 50L);

        assertEquals(List.of(31L), list.allocations().stream().map(AllocationResponse::id).toList());
        assertEquals("MOB-42", list.allocations().get(0).task().key());
    }

    // --- team capacity card (§3.7) ---

    @Test
    void theCardCountsAllocatableMembersWithAProjectAllocationThisWeek() {
        when(access.requireVisible(10L, actor)).thenReturn(accessAs(actor, ProjectRole.PROJECT_MANAGER));
        when(members.findAllWithUserAndRolesByProjectId(10L)).thenReturn(List.of(member(damir, ProjectRole.MEMBER),
                member(amir, ProjectRole.MEMBER), member(actor, ProjectRole.PROJECT_MANAGER),
                member(viewer, ProjectRole.VIEWER)));
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        when(allocations.findLiveByProjectId(10L)).thenReturn(List.of(
                allocation(30L, damir, null, 60, monday.minusDays(10), monday.plusDays(2)),
                allocation(31L, amir, task, 25, monday, monday.plusDays(6)),
                allocation(32L, actor, null, 50, monday.plusDays(7), null),
                allocation(33L, viewer, null, 50, monday, null)));

        TeamCapacitySummaryResponse card = service.summary(actor, 10L);

        assertEquals(1, card.allocatedThisWeek(), "only Damir: a task allocation, next week and a Viewer do not count");
        assertNull(card.myAllocationThisWeek());
        assertEquals(monday, card.weekStart());
        assertEquals(monday.plusDays(6), card.weekEnd());
    }

    @Test
    void aDevelopersCardShowsTheirHighestProjectAllocationThisWeek() {
        when(access.requireVisible(10L, damir)).thenReturn(accessAs(damir, ProjectRole.MEMBER));
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        when(allocations.findLiveByProjectIdAndUserId(10L, 7L)).thenReturn(List.of(
                allocation(30L, damir, null, 40, monday.minusDays(10), monday.plusDays(2)),
                allocation(31L, damir, null, 70, monday.plusDays(3), null),
                allocation(32L, damir, task, 90, monday, monday.plusDays(6))));

        TeamCapacitySummaryResponse card = service.summary(damir, 10L);

        assertEquals(AllocationScope.OWN, card.scope());
        assertEquals(70, card.myAllocationThisWeek(), "the task allocation is part of the project share");
        assertNull(card.allocatedThisWeek());
    }

    // --- create (§3.2) ---

    @Test
    void createSavesUnderTheProjectLockAndAudits() {
        writableAsManager();
        damirIsAllocatable();

        AllocationSaveResponse saved = service.create(actor, 10L,
                new AllocationRequest(7L, null, 60, jan(5), jan(30), "  Release crunch  "));

        assertEquals(new AllocationResponse(31L, 10L, saved.allocation().user(), null, 60, jan(5), jan(30),
                "Release crunch"), saved.allocation());
        assertEquals("Damir Gabaidullin", saved.allocation().user().name());
        assertTrue(saved.warnings().isEmpty());
        verify(projects).lockById(10L);
        verify(audit).record(workspace, actor, AuditAction.ALLOCATION_CREATED, AuditTarget.user(damir), project,
                AuditChange.of("percent", null, "60"), AuditChange.of("startDate", null, "2027-01-05"),
                AuditChange.of("endDate", null, "2027-01-30"), AuditChange.of("note", null, "Release crunch"));
        verify(events).publishEvent(argThat((Object event) -> event instanceof AllocationChanged changed
                && changed.kind() == AllocationChanged.Kind.ADDED && changed.allocation().getId() == 31L
                && changed.actor() == actor));
    }

    @Test
    void onlyMembersWithARoleOtherThanViewerCanBeAllocated() {
        writableAsManager();
        when(members.findWithRolesByProjectIdAndUserId(10L, 12L)).thenReturn(Optional.of(member(viewer, ProjectRole.VIEWER)));
        when(members.findWithRolesByProjectIdAndUserId(10L, 99L)).thenReturn(Optional.empty());

        for (long userId : new long[]{12L, 99L}) {
            BadRequestException refused = assertThrows(BadRequestException.class,
                    () -> service.create(actor, 10L, new AllocationRequest(userId, null, 60, jan(5), null, null)));
            assertEquals(AllocationService.NOT_ALLOCATABLE, refused.getMessage());
        }
        verify(allocations, never()).save(any(Allocation.class));
        verifyNoInteractions(audit, events);
    }

    @Test
    void subtasksCannotBeAllocated() {
        writableAsManager();
        damirIsAllocatable();
        Task subtask = Task.builder().id(55L).project(project).key("MOB-43").title("Part").parent(task).build();
        when(tasks.findByIdAndProjectId(55L, 10L)).thenReturn(Optional.of(subtask));

        BadRequestException refused = assertThrows(BadRequestException.class,
                () -> service.create(actor, 10L, new AllocationRequest(7L, 55L, 25, jan(5), null, null)));

        assertEquals(AllocationService.SUBTASK, refused.getMessage());
    }

    @Test
    void theEndDateMustNotBeBeforeTheStartDate() {
        writableAsManager();

        BadRequestException refused = assertThrows(BadRequestException.class,
                () -> service.create(actor, 10L, new AllocationRequest(7L, null, 60, jan(10), jan(9), null)));

        assertEquals(AllocationService.END_BEFORE_START, refused.getMessage());
    }

    @Test
    void anOverlapWithTheSameTargetIsRefusedButTouchingPeriodsAndOtherTargetsAreNot() {
        writableAsManager();
        damirIsAllocatable(allocation(30L, damir, null, 60, jan(1), jan(10)));
        when(tasks.findByIdAndProjectId(50L, 10L)).thenReturn(Optional.of(task));

        AllocationConflictException overlap = assertThrows(AllocationConflictException.class,
                () -> service.create(actor, 10L, new AllocationRequest(7L, null, 40, jan(10), jan(20), null)));
        assertEquals(ErrorCode.ALLOCATION_OVERLAP, overlap.getCode());
        assertEquals("Damir Gabaidullin already has 60% on this project from 2027-01-01 to 2027-01-10.",
                overlap.getMessage());

        assertDoesNotThrow(() -> service.create(actor, 10L, new AllocationRequest(7L, null, 40, jan(11), null, null)),
                "touching periods");
        assertDoesNotThrow(() -> service.create(actor, 10L, new AllocationRequest(7L, 50L, 25, jan(5), jan(9), null)),
                "a task allocation inside the project allocation");
    }

    @Test
    void aCompletedProjectIsReadOnly() {
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        writableAsManager();

        AllocationConflictException refused = assertThrows(AllocationConflictException.class,
                () -> service.create(actor, 10L, new AllocationRequest(7L, null, 60, jan(5), null, null)));

        assertEquals(ErrorCode.CONFLICT, refused.getCode());
        verify(projects, never()).lockById(any());
    }

    @Test
    void createReturnsTheTaskShareWarningsButStillSaves() {
        writableAsManager();
        when(members.findWithRolesByProjectIdAndUserId(10L, 7L)).thenReturn(Optional.of(member(damir, ProjectRole.MEMBER)));
        when(tasks.findByIdAndProjectId(50L, 10L)).thenReturn(Optional.of(task));
        Allocation projectShare = allocation(30L, damir, null, 20, jan(1), jan(10));
        Allocation saved = allocation(31L, damir, task, 25, jan(5), jan(12));
        when(allocations.findLiveByProjectIdAndUserId(10L, 7L))
                .thenReturn(List.of(projectShare), List.of(projectShare, saved));

        AllocationSaveResponse response = service.create(actor, 10L,
                new AllocationRequest(7L, 50L, 25, jan(5), jan(12), null));

        assertEquals(List.of(
                new AllocationWarning(AllocationWarning.Code.NO_PROJECT_ALLOCATION, jan(11), 25, 0),
                new AllocationWarning(AllocationWarning.Code.EXCEEDS_PROJECT_ALLOCATION, jan(5), 25, 20)),
                response.warnings());
        verify(allocations).save(any(Allocation.class));
    }

    // --- load check (§3.5) ---

    @Test
    void theLoadCheckAddsThePeakOfOtherActiveProjectsToThePlannedPercent() {
        when(access.require(10L, actor, ProjectPermission.ALLOCATION_MANAGE))
                .thenReturn(accessAs(actor, ProjectRole.PROJECT_MANAGER));
        damirIsAllocatable();
        when(allocations.findInOtherProjects(7L, 1L, 10L, ProjectLifecycleState.ACTIVE, jan(5)))
                .thenReturn(List.of(allocation(40L, damir, null, 50, jan(1), jan(20))));

        AllocationLoadResponse load = service.load(actor, 10L, 7L, jan(5), jan(30), 60, null, null);

        assertEquals(new AllocationLoadResponse(7L, jan(5), jan(30), jan(5), 60, 50, 110, List.of()), load);
    }

    @Test
    void theLoadCheckReplacesTheEditedAllocationWithThePlannedValues() {
        when(access.require(10L, actor, ProjectPermission.ALLOCATION_MANAGE))
                .thenReturn(accessAs(actor, ProjectRole.PROJECT_MANAGER));
        damirIsAllocatable(allocation(30L, damir, null, 60, jan(1), jan(31)),
                allocation(31L, damir, task, 50, jan(1), jan(31)));
        when(allocations.findInOtherProjects(any(), any(), any(), any(), any())).thenReturn(List.of());

        AllocationLoadResponse load = service.load(actor, 10L, 7L, jan(1), jan(31), 40, null, 30L);

        assertEquals(40, load.thisProject(), "the old 60% is not added");
        assertEquals(List.of(new AllocationWarning(AllocationWarning.Code.EXCEEDS_PROJECT_ALLOCATION, jan(1), 50, 40)),
                load.warnings(), "lowering the project share under its task shares warns");
    }

    // --- edit and delete (§3.3, §3.4) ---

    @Test
    void anEditAuditsOnlyTheChangedFieldsAndASaveWithoutChangesWritesNothing() {
        writableAsManager();
        Allocation onTask = allocation(31L, damir, task, 25, jan(1), jan(31));
        when(allocations.findProjectIdById(31L)).thenReturn(Optional.of(10L));
        when(allocations.findById(31L)).thenReturn(Optional.of(onTask));
        when(allocations.findLiveByProjectIdAndUserId(10L, 7L)).thenReturn(List.of(onTask));

        AllocationUpdateRequest request = new AllocationUpdateRequest(40, jan(1), null, null);
        AllocationSaveResponse saved = service.update(actor, 31L, request);
        service.update(actor, 31L, request);

        assertEquals(40, saved.allocation().percent());
        assertNull(saved.allocation().endDate());
        verify(audit, times(1)).record(workspace, actor, AuditAction.ALLOCATION_UPDATED, AuditTarget.user(damir),
                project, AuditChange.of("task", "MOB-42 Fix login", "MOB-42 Fix login"),
                AuditChange.of("percent", "25", "40"), AuditChange.of("endDate", "2027-01-31", null));
        verify(events, times(1)).publishEvent(argThat((Object event) -> event instanceof AllocationChanged changed
                && changed.kind() == AllocationChanged.Kind.CHANGED));
        verify(projects, times(2)).lockById(10L);
    }

    @Test
    void deleteIsASoftDeleteWithAnAuditEntry() {
        writableAsManager();
        Allocation projectAllocation = allocation(31L, damir, null, 60, jan(5), null);
        when(allocations.findProjectIdById(31L)).thenReturn(Optional.of(10L));
        when(allocations.findById(31L)).thenReturn(Optional.of(projectAllocation));

        service.delete(actor, 31L);

        assertNotNull(projectAllocation.getDeletedAt());
        verify(allocations, never()).delete(any(Allocation.class));
        verify(audit).record(workspace, actor, AuditAction.ALLOCATION_DELETED, AuditTarget.user(damir), project,
                AuditChange.of("percent", "60", null), AuditChange.of("startDate", "2027-01-05", null));
        verify(events).publishEvent(new AllocationChanged(AllocationChanged.Kind.REMOVED, projectAllocation, actor));
    }
}
