package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.models.TaskPriority;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetSuggestedPrioritiesTool implements AiTool<GetSuggestedPrioritiesTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "true for only the tasks whose priority should be raised; "
                    + "omit for every open task")
            Boolean mismatchesOnly,
            @ToolParam(required = false, description = "Page number from 0; each page has up to 50 tasks")
            @PositiveOrZero Integer page) { }

    /** Only the factors that added to the score: full explanations of 50 tasks would cost too many tokens. */
    record Row(int position, Long taskId, String key, String title, String status, int score,
               TaskPriority currentPriority, TaskPriority suggestedPriority, String hint, List<Reason> reasons) { }

    record Reason(String factor, Object value, double points) { }

    private final InsightService insights;
    private final AiSources sources;

    @Override public String name() { return "get_suggested_priorities"; }
    @Override public String label() { return "Read the suggested priorities"; }
    @Override public String description() {
        return "List this project's open tasks in the suggested order of work, most urgent first, each with its "
                + "score from 0 to 100, the reasons for it, its current and suggested priority, and what must be "
                + "finished first when it is blocked. Use it for 'what should we work on next' and 'which "
                + "priorities should change'.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        int page = input.page() == null ? 0 : input.page();
        var result = insights.priorities(context.user(), context.projectId(),
                Boolean.TRUE.equals(input.mismatchesOnly()), PageRequest.of(page, ToolResult.MAX_ITEMS));
        List<Row> rows = result.content().stream().map(t -> new Row(t.position(), t.taskId(), t.key(), t.title(),
                t.statusName(), t.score(), t.currentPriority(), t.suggestedPriority(), t.hint(),
                t.explanation().factors().stream().filter(f -> f.contribution() > 0)
                        .map(f -> new Reason(f.label(), f.value(), f.contribution())).toList())).toList();
        return ToolResult.ok(Map.of("tasks", rows, "page", page, "totalTasks", result.totalElements()),
                rows.stream().map(t -> sources.task(context, t.taskId(), t.key() + " " + t.title())).toList());
    }
}
