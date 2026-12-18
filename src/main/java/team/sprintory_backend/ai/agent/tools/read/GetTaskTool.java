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
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.dependency.dto.DependencyTaskSummary;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.dto.MilestoneSummary;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.search.dto.SearchResultType;
import team.sprintory_backend.search.dto.UniversalSearchFilters;
import team.sprintory_backend.search.dto.UniversalSearchResult;
import team.sprintory_backend.search.services.UniversalSearchService;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class GetTaskTool implements AiTool<GetTaskTool.Input> {

    /** Enough for the model to summarize a task; longer descriptions are cut. */
    static final int MAX_DESCRIPTION = 2000;

    public record Input(
            @ToolParam(description = "A task key like MOB-42, or a task id")
            @NotBlank @Size(max = 30) String task) { }

    record Detail(Long taskId, String key, String title, TaskType type, TaskPriority priority, String status,
                  List<Long> assigneeIds, Integer storyPoints, Integer estimateMinutes, List<String> labels,
                  Long sprintId, Long parentTaskId, int subtaskTotal, int subtaskDone, int carriedOverCount,
                  boolean blocked, List<DependencyTaskSummary> openBlockers, LocalDate startDate,
                  LocalDate dueDate, MilestoneSummary milestone, boolean closedAsWontDo, Instant createdAt,
                  Instant updatedAt, String description) { }

    private final TaskApiService tasks;
    private final UniversalSearchService search;
    private final RichTextParser richText;
    private final AiSources sources;

    @Override public String name() { return "get_task"; }
    @Override public String label() { return "Read a task"; }
    @Override public String description() {
        return "Read one task of this project by key or id: status, assignees, estimate, dates, sprint, "
                + "milestone, subtask progress, open blockers and its description as plain text.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        TaskResponse t = tasks.get(context.user(), context.projectId(), taskId(search, context, input.task()));
        Detail detail = new Detail(t.id(), t.key(), t.title(), t.type(), t.priority(), t.statusName(),
                t.assigneeIds(), t.estimate(), t.estimateMinutes(), t.labels(), t.sprintId(), t.parentTaskId(),
                t.subtaskTotal(), t.subtaskDone(), t.carriedOverCount(), t.blocked(), t.openBlockers(),
                t.startDate(), t.dueDate(), t.milestone(), t.closedAsWontDo(), t.createdAt(), t.updatedAt(),
                plainText(t.description()));
        return ToolResult.ok(detail, List.of(sources.task(context, t.id(), t.key() + " " + t.title())));
    }

    /**
     * The id of a task given as an id or a key (shared with get_task_dependencies). A key is found through
     * universal search in this project, exact match only; the caller's TaskApiService.get still checks the
     * id belongs to the project.
     */
    static Long taskId(UniversalSearchService search, AiToolContext context, String task) {
        String value = task.trim();
        if (value.matches("\\d{1,18}")) return Long.valueOf(value);
        var filters = new UniversalSearchFilters(value, Set.of(SearchResultType.TASK), null, context.projectId());
        return search.search(context.user(), filters, PageRequest.of(0, ToolResult.MAX_ITEMS)).content().stream()
                .filter(hit -> value.equalsIgnoreCase(hit.taskKey()))
                .map(UniversalSearchResult::id)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    /** TipTap JSON as plain text; descriptions saved before 4 Nov 2026 may already be plain text. */
    private String plainText(String description) {
        if (description == null || description.isBlank()) return null;
        String text;
        try {
            text = richText.parse(description).plainText();
        } catch (InvalidRichTextException e) {
            text = description;
        }
        return text.length() <= MAX_DESCRIPTION ? text : text.substring(0, MAX_DESCRIPTION) + " …";
    }
}
