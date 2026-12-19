package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.project.models.ProjectPermission;

@Component
@RequiredArgsConstructor
public class RisksAndBottlenecksTool implements AiTool<NoInput> {
    private final InsightService insights;

    @Override public String name() { return "risks_and_bottlenecks"; }
    @Override public String label() { return "Read risks and bottlenecks"; }
    @Override public String description() { return "Read the same delay risks and bottlenecks as the Assistant, with explanations and sources."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        var all = insights.list(context.user(), context.projectId(), null, false).insights().stream()
                .filter(i -> i.type() == InsightType.DELAY_RISK || i.type() == InsightType.BOTTLENECK).toList();
        return ListInsightsTool.compact(all);
    }
}
