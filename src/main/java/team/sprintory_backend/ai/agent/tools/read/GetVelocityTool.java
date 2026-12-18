package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.services.SprintService;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GetVelocityTool implements AiTool<GetVelocityTool.Input> {

    /** The velocity page's default. */
    static final int DEFAULT_LIMIT = 6;

    public record Input(
            @ToolParam(required = false, description = "How many recent completed sprints, 1 to 20; default 6")
            @Min(1) @Max(20) Integer limit) { }

    private final SprintService sprints;
    private final AiSources sources;

    @Override public String name() { return "get_velocity"; }
    @Override public String label() { return "Read the velocity"; }
    @Override public String description() {
        return "Read the committed and completed points of recent completed sprints, oldest first, and the "
                + "average velocity of the last three. Cancelled sprints never count.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var velocity = sprints.velocity(context.user(), context.projectId(),
                input.limit() == null ? DEFAULT_LIMIT : input.limit());
        return ToolResult.ok(velocity, List.of(sources.project(context, SourceType.REPORT, "Velocity")));
    }
}
