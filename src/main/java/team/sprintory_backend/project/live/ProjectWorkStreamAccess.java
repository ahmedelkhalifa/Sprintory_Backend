package team.sprintory_backend.project.live;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;

/** A short JDBC read rather than a JPA read on a long-lived OpenEntityManagerInView request. */
@Component
@RequiredArgsConstructor
public class ProjectWorkStreamAccess {
    private final JdbcTemplate jdbc;

    public void require(long projectId, long userId) {
        var rows = jdbc.queryForList("""
                select wm.role as workspace_role, pm.id as member_id, r.role as project_role
                from projects p join workspace_members wm on wm.workspace_id=p.workspace_id and wm.user_id=?
                join users u on u.id=wm.user_id and u.enabled
                left join project_members pm on pm.project_id=p.id and pm.user_id=u.id
                left join project_member_roles r on r.project_member_id=pm.id
                where p.id=?
                """, userId, projectId);
        if (rows.isEmpty() || (rows.get(0).get("member_id") == null
                && !"WORKSPACE_ADMIN".equals(rows.get(0).get("workspace_role")))) {
            throw new ResourceNotFoundException("Project not found.");
        }
        boolean canView = rows.stream().map(row -> (String) row.get("project_role"))
                .filter(java.util.Objects::nonNull).map(ProjectRole::valueOf)
                .anyMatch(role -> role.permissions().contains(ProjectPermission.VIEW_WORK));
        if (!canView) throw new AccessDeniedException("Project permission required: VIEW_WORK");
    }
}
