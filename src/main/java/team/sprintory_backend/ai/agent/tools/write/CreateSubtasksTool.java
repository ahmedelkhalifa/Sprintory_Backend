package team.sprintory_backend.ai.agent.tools.write;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.CreateSubtasksAction;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.ai.agent.proposals.ProposalText;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.agent.tools.read.GetTaskTool;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.search.services.UniversalSearchService;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CreateSubtasksTool implements AiTool<CreateSubtasksTool.Input> {

    public record Input(
            @ToolParam(description = "The parent task's key like MOB-42, or its id; a subtask cannot be a parent")
            @NotBlank @Size(max = 30) String parent,
            @ToolParam(description = "1 to 20 new subtasks")
            @NotEmpty List<@NotNull NewSubtask> subtasks) { }

    public record NewSubtask(
            String title,
            @ToolParam(required = false, description = "Plain text, no Markdown. @[7] mentions the person with user id 7")
            String description,
            @ToolParam(required = false, description = "User ids, from find_member")
            List<Long> assigneeIds,
            @ToolParam(required = false, description = "A board column, from get_board; the first one if left out")
            Long statusId,
            @ToolParam(required = false, description = "Time estimate in minutes")
            Integer estimateMinutes,
            @ToolParam(required = false) List<String> labels) { }

    private final ProposalService proposals;
    private final CreateSubtasksAction action;
    private final ProposalText text;
    private final UniversalSearchService search;

    @Override public String name() { return "create_subtasks"; }
    @Override public String label() { return "Prepared new subtasks"; }
    @Override public String description() {
        return "Prepare subtasks of one task for the user to review, for example to split it into steps. Nothing "
                + "is created until the user applies the proposal. Put all subtasks of one request into one call.";
    }
    @Override public ToolKind kind() { return ToolKind.WRITE; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        Long parentId = GetTaskTool.taskId(search, context, input.parent());
        List<CreateSubtasksAction.Item> items = input.subtasks().stream()
                .map(s -> new CreateSubtasksAction.Item(parentId, s.title(),
                        text.toRichText(context, s.description()), s.assigneeIds(), s.statusId(),
                        s.estimateMinutes(), s.labels()))
                .toList();
        return ToolResult.proposal(proposals.create(context, action, items));
    }
}
