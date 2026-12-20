package team.sprintory_backend.ai.agent.tools.write;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.CreateTasksAction;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.ai.agent.proposals.ProposalText;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CreateTasksTool implements AiTool<CreateTasksTool.Input> {

    public record Input(
            @ToolParam(description = "1 to 20 new tasks")
            @NotEmpty List<@NotNull NewTask> tasks) { }

    public record NewTask(
            String title,
            @ToolParam(required = false) TaskType type,
            @ToolParam(required = false) TaskPriority priority,
            @ToolParam(required = false, description = "Plain text, no Markdown. @[7] mentions the person with user id 7")
            String description,
            @ToolParam(required = false, description = "User ids, from find_member")
            List<Long> assigneeIds,
            @ToolParam(required = false, description = "Story points")
            Integer estimate,
            @ToolParam(required = false) List<String> labels,
            @ToolParam(required = false, description = "Set startDate and dueDate together")
            LocalDate startDate,
            @ToolParam(required = false) LocalDate dueDate,
            @ToolParam(required = false, description = "From list_sprints; only a Scrum Master can plan a sprint")
            Long sprintId,
            @ToolParam(required = false, description = "From list_milestones")
            Long milestoneId) { }

    private final ProposalService proposals;
    private final CreateTasksAction action;
    private final ProposalText text;

    @Override public String name() { return "create_tasks"; }
    @Override public String label() { return "Prepared new tasks"; }
    @Override public String description() {
        return "Prepare new top-level tasks for the user to review. Nothing is created until the user applies the "
                + "proposal. Put all tasks of one request into one call. For subtasks use create_subtasks.";
    }
    @Override public ToolKind kind() { return ToolKind.WRITE; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        List<CreateTasksAction.Item> items = input.tasks().stream()
                .map(t -> new CreateTasksAction.Item(t.title(), t.type(), t.priority(),
                        text.toRichText(context, t.description()), t.assigneeIds(), t.estimate(), t.labels(),
                        t.startDate(), t.dueDate(), t.sprintId(), t.milestoneId()))
                .toList();
        return ToolResult.proposal(proposals.create(context, action, items));
    }
}
