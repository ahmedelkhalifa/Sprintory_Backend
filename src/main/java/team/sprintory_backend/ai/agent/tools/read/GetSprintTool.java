package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.services.SprintService;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GetSprintTool implements AiTool<GetSprintTool.Input> {

    public record Input(
            @ToolParam(description = "The sprint id, from list_sprints")
            @NotNull @Positive Long sprintId) { }

    private final SprintService sprints;
    private final AiSources sources;

    @Override public String name() { return "get_sprint"; }
    @Override public String label() { return "Read a sprint"; }
    @Override public String description() {
        return "Read one sprint of this project by id, ended ones included: status, dates, goal, capacity, "
                + "points, and for an ended sprint its outcome.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        SprintResponse sprint = inProject(sprints, context, input.sprintId());
        return ToolResult.ok(ListSprintsTool.SprintView.of(sprint),
                List.of(sources.sprint(context, sprint.id(), sprint.name())));
    }

    /**
     * SprintService.get takes only the id: a sprint of another project answers the API's own 404, so the
     * model can never read outside this project (shared with get_burndown).
     */
    static SprintResponse inProject(SprintService sprints, AiToolContext context, Long sprintId) {
        SprintResponse sprint = sprints.get(context.user(), sprintId);
        if (!context.projectId().equals(sprint.projectId())) throw new ResourceNotFoundException("Sprint not found.");
        return sprint;
    }
}
