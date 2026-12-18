package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.models.SprintGoalAchieved;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.services.SprintService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListSprintsTool implements AiTool<NoInput> {

    /** How many ended sprints are listed, newest first. */
    static final int ENDED = 10;

    /** A sprint without its task id list (get_sprint shares it); the counts are enough. */
    record SprintView(Long sprintId, String name, String goal, SprintStatus status, LocalDate startDate,
                      LocalDate endDate, Integer capacity, int selectedPoints, boolean overCapacity,
                      Integer committedPoints, Integer completedPoints, Integer unfinishedPoints, int taskCount,
                      int unestimatedTasks, Instant endedAt, SprintGoalAchieved goalAchieved, String goalNote,
                      String cancelReason) {
        static SprintView of(SprintResponse s) {
            return new SprintView(s.id(), s.name(), s.goal(), s.status(), s.startDate(), s.endDate(), s.capacity(),
                    s.selectedPoints(), s.overCapacity(), s.committedPoints(), s.completedPoints(),
                    s.unfinishedPoints(), s.taskIds().size(), s.unestimatedTaskIds().size(), s.completedAt(),
                    s.goalAchieved(), s.goalNote(), s.cancelReason());
        }
    }

    private final SprintService sprints;
    private final AiSources sources;

    @Override public String name() { return "list_sprints"; }
    @Override public String label() { return "Listed the sprints"; }
    @Override public String description() {
        return "List this Scrum project's planned and active sprints and its last " + ENDED + " ended ones, "
                + "with status, dates, goal, capacity and points. Use it to find a sprint id.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        List<SprintResponse> found = new ArrayList<>(sprints.list(context.user(), context.projectId()));
        found.addAll(sprints.history(context.user(), context.projectId(), PageRequest.of(0, ENDED)).content());
        return ToolResult.ok(Map.of("sprints", found.stream().map(SprintView::of).toList()),
                found.stream().map(s -> sources.sprint(context, s.id(), s.name())).toList());
    }
}
