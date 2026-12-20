package team.sprintory_backend.ai.agent.tools.write;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.AddCommentAction;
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
public class AddCommentTool implements AiTool<AddCommentTool.Input> {

    public record Input(
            @ToolParam(description = "A task or subtask key like MOB-42, or its id")
            @NotBlank @Size(max = 30) String task,
            @ToolParam(description = "Plain text, no Markdown. @[7] mentions and notifies the person with user id 7, from find_member")
            @NotBlank String body) { }

    private final ProposalService proposals;
    private final AddCommentAction action;
    private final ProposalText text;
    private final UniversalSearchService search;

    @Override public String name() { return "add_comment"; }
    @Override public String label() { return "Prepared a comment"; }
    @Override public String description() {
        return "Prepare a comment on a task, written in the user's name, for the user to review. It is posted only "
                + "when the user applies the proposal.";
    }
    @Override public ToolKind kind() { return ToolKind.WRITE; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.COMMENT; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override
    public ToolResult execute(AiToolContext context, Input input) {
        return ToolResult.proposal(proposals.create(context, action, List.of(new AddCommentAction.Item(
                GetTaskTool.taskId(search, context, input.task()), text.toRichText(context, input.body())))));
    }
}
