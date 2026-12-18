package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.project.dto.ActiveSprintSummary;
import team.sprintory_backend.project.dto.ProjectBoardColumnResponse;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectBoardService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetBoardTool implements AiTool<NoInput> {

    /** Task counts are top-level tasks; {@code sprintTaskCount} only on Scrum boards. */
    record Column(Long id, String name, BoardColumnCategory category, Integer wipLimit, long taskCount,
                  boolean wipExceeded, Long sprintTaskCount) {
        static Column of(ProjectBoardColumnResponse c) {
            return new Column(c.id(), c.name(), c.category(), c.wipLimit(), c.taskCount(), c.wipExceeded(),
                    c.sprintTaskCount());
        }
    }

    private final ProjectBoardService boards;
    private final AiSources sources;

    @Override public String name() { return "get_board"; }
    @Override public String label() { return "Read the board"; }
    @Override public String description() {
        return "Read the board: its columns in order with their category (TODO, IN_PROGRESS, DONE), WIP limits "
                + "and task counts, and on Scrum boards the active sprint's points. Use it for questions about "
                + "the flow of work or columns over their WIP limit.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        var board = boards.get(context.user(), context.projectId());
        ActiveSprintSummary sprint = board.activeSprint();
        Map<String, Object> data = new HashMap<>();
        data.put("columns", board.columns().stream().map(Column::of).toList());
        if (sprint != null) data.put("activeSprint", sprint);
        return ToolResult.ok(data, List.of(sources.project(context, SourceType.COLUMN, "Board")));
    }
}
