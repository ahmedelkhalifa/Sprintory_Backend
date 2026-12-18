package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.dto.ActiveSprintSummary;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectBoardService;
import team.sprintory_backend.project.services.ProjectService;

import java.util.List;

/** Also read by AgentService before the first model call, for the system message (docs/ai-docs.md §11.3). */
@Component
@RequiredArgsConstructor
public class GetProjectContextTool implements AiTool<NoInput> {

    record Context(String name, String key, ProjectTemplate template, ProjectLifecycleState lifecycle,
                   boolean readOnly, List<ProjectRole> askerRoles, List<Column> columns,
                   ActiveSprintSummary activeSprint, List<ListMembersTool.Member> members, boolean moreMembers) { }

    record Column(Long id, String name, BoardColumnCategory category) { }

    private final ProjectService projects;
    private final ProjectBoardService boards;
    private final AiSources sources;

    @Override public String name() { return "get_project_context"; }
    @Override public String label() { return "Read the project overview"; }
    @Override public String description() {
        return "Read this project's overview: name, key, template, status, board columns, active sprint, "
                + "members with their roles, and the asking user's roles. It was given at the start; "
                + "call it again only if you need it refreshed.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        var project = context.access().project();
        var board = boards.get(context.user(), context.projectId());
        var page = projects.listMembers(context.user(), context.projectId(), null,
                PageRequest.of(0, ToolResult.MAX_ITEMS));
        var members = page.content().stream().map(ListMembersTool.Member::of).toList();
        Context data = new Context(project.getName(), project.getKey(), project.getTemplate(),
                project.getLifecycleStatus(),
                project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE || project.getWorkspace().isArchived(),
                context.access().projectMember().getRoles().stream().sorted().toList(),
                board.columns().stream().map(c -> new Column(c.id(), c.name(), c.category())).toList(),
                board.activeSprint(), members, page.totalElements() > members.size());
        return ToolResult.ok(data, List.of(sources.project(context, SourceType.PROJECT, project.getName())));
    }
}
