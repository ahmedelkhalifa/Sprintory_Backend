package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.timelog.services.TimeEntryService;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListOwnTimeEntriesTool implements AiTool<ListOwnTimeEntriesTool.Input> {
    public record Input(@NotNull @Positive Long taskId) { }
    private final TimeEntryService time;
    private final TaskApiService tasks;
    private final AiSources sources;

    @Override public String name() { return "list_own_time_entries"; }
    @Override public String label() { return "Read your own time entries"; }
    @Override public String description() { return "Find the asking user's own time entry ids for a task in this project. No other user's entries."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.LOG_TIME; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public ToolResult execute(AiToolContext c, Input i) {
        var task = tasks.get(c.user(), c.projectId(), i.taskId());
        var entries = time.mine(c.user(), i.taskId(), true);
        return ToolResult.ok(Map.of("entries", entries.stream().limit(ToolResult.MAX_ITEMS).toList(),
                "truncated", entries.size() > ToolResult.MAX_ITEMS),
                List.of(sources.task(c, task.id(), task.key()+" "+task.title())));
    }
}
