package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.dto.InsightResponse;
import team.sprintory_backend.ai.models.InsightSeverity;
import team.sprintory_backend.ai.models.SubjectType;
import team.sprintory_backend.ai.models.InsightSubject;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.models.SuggestedAction;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.project.models.ProjectPermission;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListInsightsTool implements AiTool<ListInsightsTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "Only insights of this type; omit for all")
            InsightType type) { }

    /** Only what the model needs: 50 full insights, resent on every later call, cost too many tokens. */
    record Row(InsightType type, InsightSeverity severity, int score, String title, InsightSubject subject,
               List<Reason> reasons, List<String> suggestedActions) { }

    record Reason(String factor, Object value, double points) { }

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
        return compact(all);
    }

    static ToolResult compact(List<InsightResponse> all) {
        var list = all.stream().limit(ToolResult.MAX_ITEMS).toList();
        List<Row> rows = list.stream().map(i -> new Row(i.type(), i.severity(), i.score(), i.title(), i.subject(),
                i.explanation().factors().stream().filter(f -> f.contribution() != 0
                                || (i.type() == InsightType.DELAY_RISK && i.subject().type() == SubjectType.MILESTONE))
                        .map(f -> new Reason(f.label(), f.value(), f.contribution())).toList(),
                i.suggestedActions().stream().map(SuggestedAction::label).toList())).toList();
        // The first source of an insight is its subject (docs/ai-docs.md §2.3).
        return ToolResult.ok(Map.of("insights", rows, "truncated", all.size() > list.size()),
                list.stream().flatMap(i -> i.explanation().sources().stream().limit(1)).distinct().toList());
    }
}
