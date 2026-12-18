package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectService;

@Component
@RequiredArgsConstructor
public class FindMemberTool implements AiTool<FindMemberTool.Input> {

    public record Input(
            @ToolParam(description = "A first name or a last name, or part of one; not both together")
            @NotBlank @Size(max = 100) String name) { }

    private final ProjectService projects;
    private final AiSources sources;

    @Override public String name() { return "find_member"; }
    @Override public String label() { return "Looked up a member"; }
    @Override public String description() {
        return "Find people in this project by first or last name, with their user ids and project roles. "
                + "Use it when the user names a person, before filtering tasks by assignee.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        return ListMembersTool.result(context, projects.listMembers(context.user(), context.projectId(),
                input.name(), PageRequest.of(0, ToolResult.MAX_ITEMS)), sources);
    }
}
