package team.sprintory_backend.project.services;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.calendar.repositories.CalendarFeedRepository;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.notification.events.ProjectMemberAdded;
import team.sprintory_backend.notification.events.ProjectRolesChanged;
import team.sprintory_backend.notification.repositories.TaskWatcherRepository;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.dto.AddProjectMembersRequest;
import team.sprintory_backend.project.dto.AddTeamToProjectRequest;
import team.sprintory_backend.project.dto.CreateProjectRequest;
import team.sprintory_backend.project.dto.ProjectMemberResponse;
import team.sprintory_backend.project.dto.ProjectResponse;
import team.sprintory_backend.project.dto.UpdateProjectRequest;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.project.exceptions.InvalidProjectRolesException;
import team.sprintory_backend.project.exceptions.LastProjectManagerException;
import team.sprintory_backend.project.exceptions.ProjectKeyTakenException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.team.models.Team;
import team.sprintory_backend.team.repositories.TeamMemberRepository;
import team.sprintory_backend.team.repositories.TeamRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * R02 project membership, and R06 project creation with a key and a template board.
 * Access rules live in {@link ProjectAccess}: membership is managed by whoever holds
 * MANAGE_MEMBERS, i.e. the project's Project Managers and the workspace's admins.
 */
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final team.sprintory_backend.project.charter.repositories.ProjectCharterRepository charterRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final WorkspaceAccess workspaceAccess;
    private final ProjectAccess projectAccess;
    private final ProjectBoardService projectBoardService;
    private final TaskRepository taskRepository;
    private final TaskWatcherRepository taskWatcherRepository;
    private final AllocationRepository allocationRepository;
    private final CalendarFeedRepository calendarFeedRepository;
    private final AuditLogService auditLog;
    private final ApplicationEventPublisher events;

    /** Any member of an active workspace can create a project, and becomes its Project Manager. */
    @Transactional
    public ProjectResponse create(User user, Long workspaceId, CreateProjectRequest request) {
        WorkspaceMember creator = workspaceAccess.requireActiveMember(workspaceId, user);
        Workspace workspace = creator.getWorkspace();
        String key = request.key().trim().toUpperCase(Locale.ROOT);
        // The unique constraint on (workspace_id, project_key) catches a concurrent create (409).
        if (projectRepository.existsByWorkspaceIdAndKey(workspaceId, key)) {
            throw new ProjectKeyTakenException("The key " + key + " is already used in this workspace.");
        }
        Project project = projectRepository.save(Project.builder()
                .workspace(workspace)
                .name(request.name().trim())
                .key(key)
                .description(normalizeDescription(request.description()))
                .template(request.template())
                .build());
        projectMemberRepository.save(newMember(project, user, ProjectRole.PROJECT_MANAGER));
        charterRepository.save(new team.sprintory_backend.project.charter.models.ProjectCharter(project));
        projectBoardService.initialize(project);
        auditLog.record(workspace, user, AuditAction.PROJECT_CREATED, AuditTarget.project(project), project,
                AuditChange.of("name", null, project.getName()),
                AuditChange.of("key", null, project.getKey()),
                AuditChange.of("template", null, project.getTemplate().name()));
        return responseFor(project, Set.of(ProjectRole.PROJECT_MANAGER), creator.isAdmin());
    }

    /** Admins see every project of the workspace, members only the projects they belong to. */
    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(User user, Long workspaceId, String q, Pageable pageable) {
        return list(user, workspaceId, q, pageable, false);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(User user, Long workspaceId, String q, Pageable pageable,
                                               boolean showArchived) {
        return list(user, workspaceId, q, pageable, showArchived, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(User user, Long workspaceId, String q, Pageable pageable,
                                               boolean showArchived, ProjectLifecycleState state) {
        WorkspaceMember membership = workspaceAccess.requireMember(workspaceId, user);
        String pattern = Pageables.containsPattern(q);
        Pageable page = Pageables.withoutSort(pageable);
        Page<Project> projects = state != null
                ? (membership.isAdmin() ? projectRepository.searchByState(workspaceId, pattern, state, page)
                   : projectRepository.searchByStateForMember(workspaceId, user.getId(), pattern, state, page))
                : membership.isAdmin()
                ? (showArchived ? projectRepository.searchIncludingArchived(workspaceId, pattern, page)
                                : projectRepository.searchByWorkspaceId(workspaceId, pattern, page))
                : (showArchived ? projectRepository.searchIncludingArchivedForMember(workspaceId, user.getId(), pattern, page)
                                : projectRepository.searchByWorkspaceIdAndMemberId(workspaceId, user.getId(), pattern, page));
        // Load the caller's roles for the page in one query; workspace admins may not be project members.
        List<Long> ids = projects.getContent().stream().map(Project::getId).toList();
        Map<Long, Set<ProjectRole>> rolesByProject = new HashMap<>();
        if (!ids.isEmpty()) {
            projectMemberRepository.findWithRolesByProjectIdsAndUserId(ids, user.getId())
                    .forEach(member -> rolesByProject.put(member.getProject().getId(), member.getRoles()));
        }
        return PageResponse.from(projects.map(project -> responseFor(project,
                rolesByProject.getOrDefault(project.getId(), Set.of()), membership.isAdmin())));
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(User user, Long projectId) {
        ProjectAccessResult access = projectAccess.requireVisible(projectId, user);
        return ProjectResponse.from(access.project(), rolesOf(access), access.permissions());
    }

    /**
     * Project settings: name and description. Needs EDIT_SETTINGS (Project Managers and workspace
     * admins) and an active workspace. The key and the template cannot change.
     */
    @Transactional
    public ProjectResponse update(User user, Long projectId, UpdateProjectRequest request) {
        ProjectAccessResult access = projectAccess.requireActive(projectId, user, ProjectPermission.EDIT_SETTINGS);
        Project project = request.sprintLengthDays() == null ? access.project()
                : projectRepository.lockById(projectId)
                        .orElseThrow(() -> new ResourceNotFoundException("Project not found."));
        List<AuditChange> changes = new ArrayList<>();
        if (request.name() != null) {
            String oldName = project.getName();
            project.setName(request.name().trim());
            if (!project.getName().equals(oldName)) {
                changes.add(AuditChange.of("name", oldName, project.getName()));
            }
        }
        if (request.description() != null) {
            String oldDescription = project.getDescription();
            project.setDescription(normalizeDescription(request.description()));
            if (!Objects.equals(oldDescription, project.getDescription())) {
                changes.add(AuditChange.of("description", oldDescription, project.getDescription()));
            }
        }
        if (request.sprintLengthDays() != null) {
            if (project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
                throw new SprintConflictException("Sprints are read-only when the project is completed or archived.");
            }
            if (request.sprintLengthDays() < 2 || request.sprintLengthDays() > 90) {
                throw new BadRequestException("Sprint length must be between 2 and 90 calendar days.");
            }
            if (project.getTemplate() != ProjectTemplate.SCRUM) {
                throw new BadRequestException("Sprint length applies only to Scrum projects.");
            }
            int old = project.getSprintLengthDays();
            int value = request.sprintLengthDays();
            if (old != value) {
                project.setSprintLengthDays(value);
                changes.add(AuditChange.of("sprintLengthDays", String.valueOf(old), String.valueOf(value)));
            }
        }
        if (!changes.isEmpty()) {
            auditLog.record(project.getWorkspace(), user, AuditAction.PROJECT_SETTINGS_CHANGED,
                    AuditTarget.project(project), project, changes.toArray(AuditChange[]::new));
        }
        return ProjectResponse.from(project, rolesOf(access), access.permissions());
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectMemberResponse> listMembers(User user, Long projectId, String q, Pageable pageable) {
        projectAccess.requireVisible(projectId, user);
        return PageResponse.from(projectMemberRepository
                .searchByProjectId(projectId, Pageables.containsPattern(q), Pageables.withoutSort(pageable))
                .map(ProjectMemberResponse::from));
    }

    /**
     * Adds workspace members to the project. All or nothing: if any id is not a member of the
     * workspace, nobody is added (400). People already in the project are skipped.
     */
    @Transactional
    public void addMembers(User user, Long projectId, AddProjectMembersRequest request) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_MEMBERS).project();
        Set<Long> userIds = new LinkedHashSet<>(request.userIds());
        List<WorkspaceMember> members = workspaceMemberRepository
                .findAllByWorkspaceIdAndUserIdIn(project.getWorkspace().getId(), userIds);
        if (members.size() != userIds.size()) {
            throw new BadRequestException("Some users are not members of this workspace.");
        }
        for (WorkspaceMember member : members) {
            if (addIfAbsent(project, member.getUser())) {
                auditLog.record(project.getWorkspace(), user, AuditAction.PROJECT_MEMBER_ADDED,
                        AuditTarget.user(member.getUser()), project,
                        AuditChange.of("roles", null, ProjectRole.MEMBER.name()));
                events.publishEvent(new ProjectMemberAdded(project, user, member.getUser()));
            }
        }
    }

    /**
     * Copies the team's current members into the project, once: people who join the team later
     * are not added, and nobody is removed when they leave it. A team of another workspace gets
     * the same 400 as a missing one.
     */
    @Transactional
    public void addTeam(User user, Long projectId, AddTeamToProjectRequest request) {
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_MEMBERS).project();
        Team team = teamRepository.findById(request.teamId())
                .filter(found -> found.getWorkspace().getId().equals(project.getWorkspace().getId()))
                .orElseThrow(() -> new BadRequestException("Team not found in this workspace."));
        for (User teamMember : teamMemberRepository.findUsersByTeamId(team.getId())) {
            if (addIfAbsent(project, teamMember)) {
                auditLog.record(project.getWorkspace(), user, AuditAction.PROJECT_MEMBER_ADDED,
                        AuditTarget.user(teamMember), project,
                        AuditChange.of("roles", null, ProjectRole.MEMBER.name()),
                        AuditChange.of("viaTeam", null, team.getName()));
                events.publishEvent(new ProjectMemberAdded(project, user, teamMember));
            }
        }
    }

    /**
     * Removing someone who is not in the project changes nothing and still succeeds. The last
     * Project Manager cannot be removed (409).
     */
    @Transactional
    public void removeMember(User user, Long projectId, Long userId) {
        projectRepository.lockById(projectId);
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_MEMBERS).project();
        Optional<ProjectMember> target = projectMemberRepository.findWithRolesByProjectIdAndUserId(project.getId(), userId);
        if (target.isPresent() && target.get().hasRole(ProjectRole.PROJECT_MANAGER)) {
            requireAnotherManager(project);
        }
        // Snapshot before the bulk delete, which bypasses the loaded entity.
        AuditTarget removed = target.map(member -> AuditTarget.user(member.getUser())).orElse(null);
        String oldRoles = target.map(member -> rolesText(member.getRoles())).orElse(null);
        int deleted = projectMemberRepository.deleteByProjectIdAndUserId(project.getId(), userId);
        // Only project members may be assignees (story 9).
        taskRepository.unassignInProject(project.getId(), userId);
        // Nothing more from this project reaches them (docs/notifications-docs.md §7).
        taskWatcherRepository.deleteInProject(project.getId(), userId);
        // Running allocations end today, future ones go (docs/allocations-docs.md §5).
        allocationRepository.endOrDeleteInProject(project.getId(), userId);
        // Their feed of this project stops for good (docs/integrations-docs.md §5).
        calendarFeedRepository.deleteInProject(project.getId(), userId);
        if (deleted > 0 && removed != null) {
            auditLog.record(project.getWorkspace(), user, AuditAction.PROJECT_MEMBER_REMOVED, removed, project,
                    AuditChange.of("roles", oldRoles, null));
        }
    }

    /**
     * Replaces a member's project roles with {@code roles}, which covers assigning, changing and
     * removing roles in one call. The set must be non-empty, may hold Viewer only on its own, may
     * hold only roles the project's template offers, and must not take the role away from the
     * last Project Manager.
     */
    @Transactional
    public ProjectMemberResponse setRoles(User user, Long projectId, Long userId, Set<ProjectRole> roles) {
        projectRepository.lockById(projectId);
        Project project = projectAccess.requireActive(projectId, user, ProjectPermission.MANAGE_ROLES).project();
        ProjectMember target = projectMemberRepository.findWithRolesByProjectIdAndUserId(project.getId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found."));
        Set<ProjectRole> wanted = validRoles(project, roles);
        if (target.hasRole(ProjectRole.PROJECT_MANAGER) && !wanted.contains(ProjectRole.PROJECT_MANAGER)) {
            requireAnotherManager(project);
        }
        // Copy first: clear() below changes the same set in place.
        String oldRoles = rolesText(target.getRoles());
        target.getRoles().clear();
        target.getRoles().addAll(wanted);
        ProjectMember saved = projectMemberRepository.save(target);
        // Only people who hold ALLOCATION_VIEW_OWN can be allocated: a Viewer-only member loses theirs.
        if (!ProjectRole.permissionsOf(wanted).contains(ProjectPermission.ALLOCATION_VIEW_OWN)) {
            allocationRepository.endOrDeleteInProject(project.getId(), userId);
        }
        String newRoles = rolesText(wanted);
        if (!newRoles.equals(oldRoles)) {
            auditLog.record(project.getWorkspace(), user, AuditAction.PROJECT_ROLES_CHANGED,
                    AuditTarget.user(target.getUser()), project, AuditChange.of("roles", oldRoles, newRoles));
            events.publishEvent(new ProjectRolesChanged(project, user, target.getUser(), wanted));
        }
        return ProjectMemberResponse.from(saved);
    }

    /** "PROJECT_MANAGER, MEMBER": declaration order, so the same set always gives the same text. */
    private static String rolesText(Set<ProjectRole> roles) {
        return roles.stream().sorted().map(Enum::name).collect(Collectors.joining(", "));
    }

    /** The caller's own project roles; empty for a workspace admin who is not in the project. */
    private static Set<ProjectRole> rolesOf(ProjectAccessResult access) {
        return access.projectMember() == null ? Set.of() : access.projectMember().getRoles();
    }

    /** Trimmed; blank means "no description" and is stored as null. */
    private static String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private static ProjectResponse responseFor(Project project, Set<ProjectRole> roles, boolean workspaceAdmin) {
        Set<ProjectPermission> permissions = EnumSet.noneOf(ProjectPermission.class);
        permissions.addAll(ProjectRole.permissionsOf(roles));
        if (workspaceAdmin) {
            permissions.addAll(ProjectPermission.WORKSPACE_ADMIN);
        }
        return ProjectResponse.from(project, roles, permissions);
    }

    /** True when the person was added, false when they were already in the project. */
    private boolean addIfAbsent(Project project, User user) {
        if (projectMemberRepository.existsByProjectIdAndUserId(project.getId(), user.getId())) {
            return false;
        }
        projectMemberRepository.save(newMember(project, user, ProjectRole.MEMBER));
        return true;
    }

    private static ProjectMember newMember(Project project, User user, ProjectRole role) {
        return ProjectMember.builder().project(project).user(user).roles(new HashSet<>(Set.of(role))).build();
    }

    /** Callers hold the project lock, so the count cannot change before they commit. */
    private void requireAnotherManager(Project project) {
        if (projectMemberRepository.countByProjectIdAndRole(project.getId(), ProjectRole.PROJECT_MANAGER) <= 1) {
            throw new LastProjectManagerException("A project must have at least one Project Manager.");
        }
    }

    private static Set<ProjectRole> validRoles(Project project, Set<ProjectRole> roles) {
        Set<ProjectRole> wanted = EnumSet.noneOf(ProjectRole.class);
        if (roles != null) {
            roles.stream().filter(Objects::nonNull).forEach(wanted::add);
        }
        if (wanted.isEmpty()) {
            throw new InvalidProjectRolesException("A member must have at least one role.");
        }
        if (wanted.contains(ProjectRole.VIEWER) && wanted.size() > 1) {
            throw new InvalidProjectRolesException("Viewer cannot be combined with other roles.");
        }
        for (ProjectRole role : wanted) {
            if (!project.getTemplate().offers(role)) {
                throw new InvalidProjectRolesException(
                        label(role) + " is not available in " + label(project.getTemplate()) + " projects.");
            }
        }
        return wanted;
    }

    /** {@code SCRUM_MASTER} → "Scrum Master", for messages. */
    private static String label(Enum<?> value) {
        return Arrays.stream(value.name().split("_"))
                .map(word -> word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }

}