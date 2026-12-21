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
public class FindDeletedMilestonesTool implements AiTool<FindDeletedMilestonesTool.Input> {
    public record Input(@NotBlank @Size(max=255) String query) { }
    public record Row(Long id, String name) { }
    private final ProjectAccess access;
    private final JdbcTemplate jdbc;
    private final AiSources sources;

    @Override public String name() { return "find_deleted_milestones"; }
    @Override public String label() { return "Looked up deleted milestones"; }
    @Override public String description() { return "Find deleted milestones of this project by milestone name for restoration. Only ids and labels are returned."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MILESTONE_MANAGE; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public ToolResult execute(AiToolContext c, Input i) {
        access.requireMember(c.projectId(), c.user(), requiredPermission());
        var rows = jdbc.query("select id, name from milestones where project_id=? and deleted_at is not null "
                        + "and strpos(lower(name), lower(?)) > 0 order by id limit 51",
                (rs,n) -> new Row(rs.getLong(1), rs.getString(2)), c.projectId(), i.query().strip());
        return ToolResult.ok(Map.of("milestones", rows.stream().limit(ToolResult.MAX_ITEMS).toList(),
                "truncated", rows.size() > ToolResult.MAX_ITEMS),
                List.of(sources.project(c, SourceType.PROJECT, "Deleted milestones")));
    }
}
