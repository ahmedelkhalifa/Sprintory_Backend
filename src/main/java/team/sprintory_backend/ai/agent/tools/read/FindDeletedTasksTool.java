package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;

import java.util.List;
import java.util.Map;

/** No deleted-row list exists in the manual REST API; expose only ids and labels for restoration. */
@Component
@RequiredArgsConstructor
public class FindDeletedTasksTool implements AiTool<FindDeletedTasksTool.Input> {
    public record Input(@NotBlank @Size(max=255) String query) { }
    public record Row(Long id, String key, String title) { }
    private final ProjectAccess access;
    private final JdbcTemplate jdbc;
    private final AiSources sources;

    @Override public String name() { return "find_deleted_tasks"; }
    @Override public String label() { return "Looked up deleted tasks"; }
    @Override public String description() { return "Find deleted tasks of this project by task key or title for restoration. Only ids and labels are returned."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public ToolResult execute(AiToolContext c, Input i) {
        access.requireMember(c.projectId(), c.user(), requiredPermission());
        var rows = jdbc.query("select id, task_key, title from tasks where project_id=? and deleted_at is not null "
                        + "and strpos(lower(task_key || ' ' || title), lower(?)) > 0 order by id limit 51",
                (rs,n) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3)), c.projectId(), i.query().strip());
        return ToolResult.ok(Map.of("tasks", rows.stream().limit(ToolResult.MAX_ITEMS).toList(),
                "truncated", rows.size() > ToolResult.MAX_ITEMS),
                List.of(sources.project(c, SourceType.PROJECT, "Deleted tasks")));
    }
}
