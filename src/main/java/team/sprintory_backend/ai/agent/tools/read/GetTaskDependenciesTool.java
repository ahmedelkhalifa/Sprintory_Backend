package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.dependency.dto.DependencyLinkResponse;
import team.sprintory_backend.dependency.dto.DependencyTaskSummary;
import team.sprintory_backend.dependency.services.DependencyService;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.search.services.UniversalSearchService;
import team.sprintory_backend.task.services.TaskApiService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetTaskDependenciesTool implements AiTool<GetTaskDependenciesTool.Input> {

    public record Input(
            @ToolParam(description = "A task key like MOB-42, or a task id")
            @NotBlank @Size(max = 30) String task) { }

    private final TaskApiService tasks;
    private final UniversalSearchService search;
    private final DependencyService dependencies;
    private final AiSources sources;

    @Override public String name() { return "get_task_dependencies"; }
    @Override public String label() { return "Read task dependencies"; }
    @Override public String description() {
        return "Read which tasks block this task and which tasks it blocks, with their status. "
                + "Use it for 'why is X blocked' or 'what does X hold up'.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        // DependencyService takes only the task id: this read binds it to the project (404 otherwise).
        var task = tasks.get(context.user(), context.projectId(), GetTaskTool.taskId(search, context, input.task()));
        var links = dependencies.get(context.user(), task.id());
        List<DependencyTaskSummary> blockedBy = links.blockedBy().stream().map(DependencyLinkResponse::task).toList();
        List<DependencyTaskSummary> blocks = links.blocks().stream().map(DependencyLinkResponse::task).toList();
        List<InsightSource> found = new ArrayList<>();
        found.add(sources.task(context, task.id(), task.key() + " " + task.title()));
        for (DependencyTaskSummary t : blockedBy) found.add(sources.task(context, t.id(), t.key() + " " + t.title()));
        for (DependencyTaskSummary t : blocks) found.add(sources.task(context, t.id(), t.key() + " " + t.title()));
        return ToolResult.ok(Map.of("task", task.key(), "blocked", links.blocked(),
                "blockedBy", blockedBy, "blocks", blocks), found);
    }
}
