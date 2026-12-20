package team.sprintory_backend.ai.agent.proposals;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.comment.dto.CommentRequest;
import team.sprintory_backend.comment.services.CommentService;
import team.sprintory_backend.task.models.Task;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** A comment by the user on a task or subtask, mentions included (docs/ai-docs.md §15.4). */
@Component
@RequiredArgsConstructor
public class AddCommentAction implements ProposalAction<AddCommentAction.Item> {

    /** {@code body} is rich text, as the comment API takes it. */
    public record Item(Long taskId, String body) { }

    private final CommentService comments;
    private final TaskProposals support;
    private final AiSources sources;

    @Override public String type() { return "ADD_COMMENT"; }
    @Override public Class<Item> itemType() { return Item.class; }

    @Override
    public String summary(List<DescribedItem> items) {
        return items.get(0).preview().label();
    }

    @Override
    public DescribedItem describe(AiToolContext context, Item item) {
        CommentRequest request = support.valid(new CommentRequest(item.body()));
        Task task = support.task(context, item.taskId());
        InsightSource source = source(context, task);
        FieldChanges fields = new FieldChanges();
        fields.add("comment", null, support.plainText(request.body()));
        return new DescribedItem(new PreviewItem("Comment on " + source.label(), fields.changes()),
                new DescribedItem.Expected(task.getKey(), Map.of()), source, null);
    }

    @Override
    public Applied apply(AiToolContext context, Item item, Set<ConfirmationType> confirmed) {
        comments.create(context.user(), context.projectId(), item.taskId(), new CommentRequest(item.body()));
        return new Applied(source(context, support.task(context, item.taskId())), null);
    }

    private InsightSource source(AiToolContext context, Task task) {
        return sources.task(context, task.getId(), task.getKey() + " " + task.getTitle());
    }
}
