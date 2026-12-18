package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.project.models.ProjectPermission;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListInsightsTool implements AiTool<ListInsightsTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "Only insights of this type; omit for all")
            InsightType type) { }

    private final InsightService insights;

    @Override public String name() { return "list_insights"; }
    @Override public String label() { return "Read the insights"; }
    @Override public String description() {
        return "Read the project's current rule-based insights for the user (priorities, delay risks, "
                + "bottlenecks), most severe first, each with the facts behind it. An empty list means no issues found.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var all = insights.list(context.user(), context.projectId(), input.type(), false).insights();
        var list = all.stream().limit(ToolResult.MAX_ITEMS).toList();
        return ToolResult.ok(Map.of("insights", list, "truncated", all.size() > list.size()),
                list.stream().flatMap(i -> i.explanation().sources().stream()).distinct().toList());
    }
}
