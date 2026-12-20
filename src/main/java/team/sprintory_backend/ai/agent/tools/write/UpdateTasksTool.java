package team.sprintory_backend.ai.agent.tools.write;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.ai.agent.proposals.ProposalText;
import team.sprintory_backend.ai.agent.proposals.UpdateTasksAction;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.agent.tools.read.GetTaskTool;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.search.services.UniversalSearchService;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class UpdateTasksTool implements AiTool<UpdateTasksTool.Input> {

    public record Input(
            @ToolParam(description = "1 to 20 tasks to change, each listed once")
            @NotEmpty List<@NotNull @Valid Edit> tasks) { }

    public record Edit(
            @ToolParam(description = "A task or subtask key like MOB-42, or its id")
            @NotBlank @Size(max = 30) String task,
            @ToolParam(required = false) String title,
            @ToolParam(required = false) TaskType type,
            @ToolParam(required = false) TaskPriority priority,
            @ToolParam(required = false, description = "The board column to move to, from get_board")
            Long statusId,
            @ToolParam(required = false, description = "The complete new text, plain, no Markdown. @[7] mentions the person with user id 7")
            String description,
            @ToolParam(required = false, description = "The complete new list of user ids, from find_member; it replaces the current one, [] unassigns everyone")
            List<Long> assigneeIds,
            @ToolParam(required = false, description = "Story points; not for subtasks")
            Integer estimate,
            @ToolParam(required = false, description = "Time estimate in minutes; only for subtasks")
            Integer estimateMinutes,
            @ToolParam(required = false, description = "The complete new list")
            List<String> labels,
            @ToolParam(required = false, description = "Set startDate and dueDate together")
            LocalDate startDate,
            @ToolParam(required = false) LocalDate dueDate,
            @ToolParam(required = false, description = "From list_sprints; only a Scrum Master can plan a sprint")
            Long sprintId,
            @ToolParam(required = false, description = "From list_milestones")
            Long milestoneId,
            @ToolParam(required = false, description = "Fields to empty; SPRINT moves the task to the backlog")
            Set<UpdateTasksAction.Clear> clear) { }

    private final ProposalService proposals;
    private final UpdateTasksAction action;
    private final ProposalText text;
    private final UniversalSearchService search;

    @Override public String name() { return "update_tasks"; }
    @Override public String label() { return "Prepared task changes"; }
    @Override public String description() {
        return "Prepare changes to existing tasks or subtasks for the user to review: edit, assign, set the "
                + "priority, move on the board, plan in a sprint or milestone. Nothing changes until the user "
                + "applies the proposal. Send only the fields to change, and all tasks of one request in one call.";
    }
    @Override public ToolKind kind() { return ToolKind.WRITE; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        List<UpdateTasksAction.Item> items = input.tasks().stream()
                .map(t -> new UpdateTasksAction.Item(GetTaskTool.taskId(search, context, t.task()), t.title(),
                        t.type(), t.priority(), t.statusId(), text.toRichText(context, t.description()),
                        t.assigneeIds(), t.estimate(), t.estimateMinutes(), t.labels(), t.startDate(), t.dueDate(),
                        t.sprintId(), t.milestoneId(), t.clear()))
                .toList();
        return ToolResult.proposal(proposals.create(context, action, items));
    }
}
