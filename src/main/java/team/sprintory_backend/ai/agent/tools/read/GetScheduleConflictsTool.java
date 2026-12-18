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
import team.sprintory_backend.schedule.api.ScheduleFilters;
import team.sprintory_backend.schedule.dto.ScheduleConflict;
import team.sprintory_backend.schedule.dto.ScheduleTask;
import team.sprintory_backend.schedule.services.ScheduleService;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class GetScheduleConflictsTool implements AiTool<GetScheduleConflictsTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "Only conflicts touching tasks of this sprint id")
            @Positive Long sprintId,
            @ToolParam(required = false, description = "Only conflicts touching tasks of this milestone id")
            @Positive Long milestoneId) { }

    /** {@code message} names the task keys, e.g. "MOB-12 starts before MOB-9 ends". */
    record Conflict(String type, String message) { }

    private final ScheduleService schedule;
    private final AiSources sources;

    @Override public String name() { return "get_schedule_conflicts"; }
    @Override public String label() { return "Checked the schedule for conflicts"; }
    @Override public String description() {
        return "List the Timeline's date conflicts: a task that starts before a task blocking it ends, or a "
                + "task due after its milestone's target date.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var response = schedule.get(context.user(), context.projectId(), new ScheduleFilters(null, null, null,
                input.milestoneId(), input.sprintId(), null, null, null, null));
        List<ScheduleConflict> conflicts = response.conflicts().stream().limit(ToolResult.MAX_ITEMS).toList();
        Map<Long, ScheduleTask> tasks = response.tasks().stream()
                .collect(Collectors.toMap(ScheduleTask::id, Function.identity()));
        var involved = conflicts.stream().map(ScheduleConflict::taskIds).flatMap(Collection::stream).distinct()
                .map(tasks::get).filter(task -> task != null)
                .map(task -> sources.task(context, task.id(), task.key() + " " + task.title())).toList();
        return ToolResult.ok(Map.of("conflicts", conflicts.stream()
                        .map(c -> new Conflict(c.type().name(), c.message())).toList(),
                "truncated", response.conflicts().size() > conflicts.size()), involved);
    }
}
