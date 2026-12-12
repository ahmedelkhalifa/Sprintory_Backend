package team.sprintory_backend.project.dto;

import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;

import java.util.Set;
import java.time.Instant;
import team.sprintory_backend.project.models.ProjectLifecycleState;

/**
 * Project as seen by the caller. Roles are the caller's own membership roles (empty if a
 * workspace admin is not in the project). Permissions also include their workspace-admin grants.
 * The template is immutable after project creation.
 */
public record ProjectResponse(Long id, Long workspaceId, String name, String key, String description,
                              ProjectTemplate template, Set<ProjectRole> roles,
                              Set<ProjectPermission> permissions, int sprintLengthDays,
                              ProjectLifecycleState status, boolean readOnly, Instant closedAt,
                              ProjectLifecycleState archivedFrom, String archiveReason, Instant archivedAt) {
    public ProjectResponse(Long id, Long workspaceId, String name, String key, String description,
                           ProjectTemplate template, Set<ProjectRole> roles, Set<ProjectPermission> permissions,
                           int sprintLengthDays) {
        this(id, workspaceId, name, key, description, template, roles, permissions, sprintLengthDays,
                ProjectLifecycleState.ACTIVE, false, null, null, null, null);
    }
    public ProjectResponse(Long id, Long workspaceId, String name, String key, String description,
                           ProjectTemplate template, Set<ProjectRole> roles, Set<ProjectPermission> permissions) {
        this(id, workspaceId, name, key, description, template, roles, permissions, 14);
    }
    public static ProjectResponse from(Project project, Set<ProjectRole> roles,
                                       Set<ProjectPermission> permissions) {
        return new ProjectResponse(project.getId(), project.getWorkspace().getId(), project.getName(),
                project.getKey(), project.getDescription(), project.getTemplate(),
                Set.copyOf(roles), Set.copyOf(permissions), project.getSprintLengthDays(),
                project.getLifecycleStatus(), project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE
                    || project.getWorkspace().isArchived(), project.getClosedAt(), project.getArchivedFrom(),
                project.getArchiveReason(), project.getArchivedAt());
    }
}
