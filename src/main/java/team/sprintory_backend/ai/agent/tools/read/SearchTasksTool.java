package team.sprintory_backend.ai.agent.tools.read;

import jakarta.validation.constraints.NotBlank;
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
import team.sprintory_backend.search.dto.SearchResultType;
import team.sprintory_backend.search.dto.UniversalSearchFilters;
import team.sprintory_backend.search.services.UniversalSearchService;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SearchTasksTool implements AiTool<SearchTasksTool.Input> {

    public record Input(
            @ToolParam(description = "Words from the task title, or a task key like MOB-42")
            @NotBlank @Size(max = 255) String query) { }

    /** {@code parentKey} is set only for subtasks. */
    record Hit(Long taskId, String key, String title, String parentKey) { }

    private final UniversalSearchService search;
    private final AiSources sources;

    @Override public String name() { return "search_tasks"; }
    @Override public String label() { return "Searched tasks"; }
    @Override public String description() {
        return "Find tasks and subtasks of this project by words in their title. Use it when the user names "
                + "a task loosely; with an exact key like MOB-42, call get_task directly.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        var filters = new UniversalSearchFilters(input.query(), Set.of(SearchResultType.TASK), null,
                context.projectId());
        var page = search.search(context.user(), filters, PageRequest.of(0, ToolResult.MAX_ITEMS));
        var found = page.content();
        List<Hit> hits = found.stream().map(r -> new Hit(r.id(), r.taskKey(), r.title(), r.parentKey())).toList();
        return ToolResult.ok(Map.of("tasks", hits, "truncated", page.totalElements() > hits.size()),
                found.stream().map(r -> sources.task(context, r.id(), r.taskKey() + " " + r.title())).toList());
    }
}
