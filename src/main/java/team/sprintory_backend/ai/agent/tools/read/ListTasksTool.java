package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.PositiveOrZero;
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
import team.sprintory_backend.task.api.TaskListOrder;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListTasksTool implements AiTool<ListTasksTool.Input> {

    public record Input(
            @ToolParam(required = false, description = "Words from the title, or a task key")
            @Size(max = 255) String q,
            @ToolParam(required = false, description = "STORY, TASK or BUG")
            String type,
            @ToolParam(required = false, description = "HIGHEST, HIGH, MEDIUM, LOW or LOWEST")
            String priority,
            @ToolParam(required = false, description = "A board column id, from get_board")
            Long statusId,
            @ToolParam(required = false, description = "User ids of assignees, from find_member; any of them matches")
            @Size(max = 20) List<Long> assigneeIds,
            @ToolParam(required = false, description = "A sprint id, from list_sprints")
            Long sprintId,
            @ToolParam(required = false, description = "true for tasks in no sprint (the Scrum backlog)")
            Boolean noSprint,
            @ToolParam(required = false, description = "A milestone id, from list_milestones")
            Long milestoneId,
            @ToolParam(required = false, description = "true for tasks with an open blocker")
            Boolean blockedOnly,
            @ToolParam(required = false, description = "true for tasks past their due date and not done")
            Boolean overdueOnly,
            @ToolParam(required = false, description = "Page number from 0; each page has up to 50 tasks")
            @PositiveOrZero Integer page) { }

    record Row(Long taskId, String key, String title, TaskType type, TaskPriority priority, String status,
               List<Long> assigneeIds, Integer storyPoints, Long sprintId, LocalDate dueDate, boolean blocked,
               int subtaskTotal, int subtaskDone) { }

    private final TaskApiService tasks;
    private final AiSources sources;

    @Override public String name() { return "list_tasks"; }
    @Override public String label() { return "Listed tasks"; }
    @Override public String description() {
        return "List this project's top-level tasks, newest first, narrowed by any of the optional filters, "
                + "which combine. Use it for questions like 'what is assigned to X', 'what is blocked' or "
                + "'what is overdue in this sprint'.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var filters = new TaskSearchFilters(input.q(), input.type(), input.priority(), input.statusId(), null,
                null, input.sprintId(), input.noSprint(), input.blockedOnly(), input.milestoneId(), null,
                input.assigneeIds(), null, input.overdueOnly());
        int page = input.page() == null ? 0 : input.page();
        var result = tasks.list(context.user(), context.projectId(), filters, TaskListOrder.NEWEST,
                PageRequest.of(page, ToolResult.MAX_ITEMS));
        List<Row> rows = result.content().stream().map(t -> new Row(t.id(), t.key(), t.title(), t.type(),
                t.priority(), t.statusName(), t.assigneeIds(), t.estimate(), t.sprintId(), t.dueDate(), t.blocked(),
                t.subtaskTotal(), t.subtaskDone())).toList();
        return ToolResult.ok(Map.of("tasks", rows, "page", page, "totalTasks", result.totalElements()),
                result.content().stream().map(t -> sources.task(context, t.id(), t.key() + " " + t.title())).toList());
    }
}
