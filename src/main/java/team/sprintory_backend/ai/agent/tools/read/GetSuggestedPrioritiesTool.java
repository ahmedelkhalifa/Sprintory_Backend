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
import team.sprintory_backend.ai.services.PriorityOrderService;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.models.TaskPriority;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "What should we work on next": the same AI order as the Priorities page (docs/ai-docs.md §12.12); with
 * {@code mismatchesOnly}, the scored priority suggestions of §12.6 instead.
 */
@Component
@RequiredArgsConstructor
public class GetSuggestedPrioritiesTool implements AiTool<GetSuggestedPrioritiesTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "true for only the asking user's own tasks (assigned to them)")
            Boolean mine,
            @ToolParam(required = false, description = "true for only the tasks whose priority should be raised, "
                    + "with their scores, instead of the order of work")
            Boolean mismatchesOnly,
            @ToolParam(required = false, description = "Page number from 0, only with mismatchesOnly; 50 tasks a page")
            @PositiveOrZero Integer page) { }

    record OrderRow(int position, Long taskId, String key, String title, String status, List<String> assignees,
                    int score, TaskPriority currentPriority, TaskPriority suggestedPriority, String hint,
                    String reason, String assumedBlocker) { }

    /** Only the factors that added to the score: full explanations of 50 tasks would cost too many tokens. */
    record Row(int position, Long taskId, String key, String title, String status, int score,
               TaskPriority currentPriority, TaskPriority suggestedPriority, String hint, List<Reason> reasons) { }

    record Reason(String factor, Object value, double points) { }

    private final InsightService insights;
    private final PriorityOrderService orders;
    private final AiSources sources;

    @Override public String name() { return "get_suggested_priorities"; }
    @Override public String label() { return "Read the suggested priorities"; }
    @Override public String description() {
        return "The suggested order of work for this project's top 30 open tasks, first to start at the top, each "
                + "with the reason for its place, its assignees, its current and suggested priority, and what must "
                + "be finished first when it is blocked. Use it for 'what should we work on next' and 'what should I "
                + "work on' (mine). When a task has an assumedBlocker, the order assumes that task must be finished "
                + "first although no link is recorded: say so, and offer the link with add_dependency if the user "
                + "agrees. With mismatchesOnly it lists the tasks whose priority should be raised instead.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        return Boolean.TRUE.equals(input.mismatchesOnly()) ? mismatches(context, input) : order(context, input);
    }

    private ToolResult order(AiToolContext context, Input input) {
        var result = orders.order(context.user(), context.projectId(), Boolean.TRUE.equals(input.mine()));
        List<OrderRow> rows = result.rows().stream().map(r -> new OrderRow(r.position(), r.taskId(), r.key(),
                r.title(), r.statusName(), r.assignees(), r.score(), r.currentPriority(), r.suggestedPriority(),
                r.hint(), r.reason(), r.assumedBlocker() == null ? null : r.assumedBlocker().key())).toList();
        Map<String, Object> data = new HashMap<>();
        data.put("tasks", rows);
        // SCORE: the assistant's judgement was not available, so this is the rule-based score order.
        data.put("orderedBy", result.source());
        return ToolResult.ok(data,
                rows.stream().map(t -> sources.task(context, t.taskId(), t.key() + " " + t.title())).toList());
    }

    private ToolResult mismatches(AiToolContext context, Input input) {
        int page = input.page() == null ? 0 : input.page();
        var result = insights.priorities(context.user(), context.projectId(), true,
                PageRequest.of(page, ToolResult.MAX_ITEMS));
        List<Row> rows = result.content().stream().map(t -> new Row(t.position(), t.taskId(), t.key(), t.title(),
                t.statusName(), t.score(), t.currentPriority(), t.suggestedPriority(), t.hint(),
                t.explanation().factors().stream().filter(f -> f.contribution() > 0)
                        .map(f -> new Reason(f.label(), f.value(), f.contribution())).toList())).toList();
        return ToolResult.ok(Map.of("tasks", rows, "page", page, "totalTasks", result.totalElements()),
                rows.stream().map(t -> sources.task(context, t.taskId(), t.key() + " " + t.title())).toList());
    }
}
