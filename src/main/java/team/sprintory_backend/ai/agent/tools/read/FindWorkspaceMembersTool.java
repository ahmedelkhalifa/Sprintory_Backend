package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.workspace.services.WorkspaceService;

import java.util.List;
import java.util.Map;

/** Only candidates for the current project's membership; never workspace administration. */
@Component
@RequiredArgsConstructor
public class FindWorkspaceMembersTool implements AiTool<FindWorkspaceMembersTool.Input> {
    public record Input(@NotBlank @Size(max = 100) String name) { }
    public record Person(Long userId, String name) { }

    private final WorkspaceService workspaces;
    private final AiSources sources;

    @Override public String name() { return "find_workspace_members"; }
    @Override public String label() { return "Looked up potential project members"; }
    @Override public String description() { return "Find existing workspace members by name to add to this project. Returns ids and names, not emails."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_MEMBERS; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public ToolResult execute(AiToolContext c, Input i) {
        var page = workspaces.listMembers(c.user(), c.access().project().getWorkspace().getId(), i.name(),
                PageRequest.of(0, ToolResult.MAX_ITEMS));
        var people = page.content().stream().map(x -> new Person(x.userId(), x.firstName()+" "+x.lastName())).toList();
        return ToolResult.ok(Map.of("people", people, "truncated", page.totalElements() > people.size()),
                List.of(sources.project(c, SourceType.PROJECT, "Project members")));
    }
}
