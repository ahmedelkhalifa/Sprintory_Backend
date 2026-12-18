package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.models.BurndownDays;
import team.sprintory_backend.sprint.models.BurndownUnit;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.services.SprintService;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GetBurndownTool implements AiTool<GetBurndownTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "The sprint id, from list_sprints; omit it for the active sprint")
            @Positive Long sprintId) { }

    private final SprintService sprints;
    private final AiSources sources;

    @Override public String name() { return "get_burndown"; }
    @Override public String label() { return "Read the burndown"; }
    @Override public String description() {
        return "Read a sprint's burndown in story points (working days): the ideal and actual remaining points "
                + "per day, scope changes, a summary and the status (on track, behind or ahead). "
                + "Use it for 'are we on track'.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        SprintResponse sprint = input.sprintId() != null
                ? GetSprintTool.inProject(sprints, context, input.sprintId())
                : sprints.list(context.user(), context.projectId()).stream()
                        .filter(s -> s.status() == SprintStatus.ACTIVE).findFirst().orElse(null);
        if (sprint == null) {
            return ToolResult.error("NO_ACTIVE_SPRINT", "No sprint is active. Pass a sprint id from list_sprints.");
        }
        if (sprint.status() == SprintStatus.PLANNED) {
            return ToolResult.error("NOT_STARTED", "This sprint has not started, so it has no burndown yet.");
        }
        var burndown = sprints.burndown(context.user(), sprint.id(), BurndownUnit.POINTS, BurndownDays.WORKING);
        return ToolResult.ok(burndown, List.of(sources.sprint(context, sprint.id(), sprint.name() + " burndown")));
    }
}
