package team.sprintory_backend.ai.agent.proposals;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.task.dto.CreateSubtaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.services.SubtaskService;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** New subtasks of an existing task (docs/ai-docs.md §15.4). */
@Component
@RequiredArgsConstructor
public class CreateSubtasksAction implements ProposalAction<CreateSubtasksAction.Item> {

    /** {@code description} is rich text; without {@code statusId} the subtask starts in the first column. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(Long parentTaskId, String title, String description, List<Long> assigneeIds, Long statusId,
                       Integer estimateMinutes, List<String> labels) { }

    private final SubtaskService subtasks;
    private final TaskProposals support;
    private final AiSources sources;

    @Override public String type() { return "CREATE_SUBTASKS"; }
    @Override public Class<Item> itemType() { return Item.class; }

    @Override
    public String summary(List<DescribedItem> items) {
        return items.size() == 1 ? "Create subtask " + items.get(0).preview().label()
                : "Create " + items.size() + " subtasks";
    }

    @Override
    public DescribedItem describe(AiToolContext context, Item item) {
        CreateSubtaskRequest request = request(item);
        Task parent = support.task(context, item.parentTaskId());
        String parentLabel = parent.getKey() + " " + parent.getTitle();
        FieldChanges fields = new FieldChanges();
        fields.add("parent", null, parentLabel);
        fields.add("title", null, request.title().strip());
        fields.add("description", null, support.plainText(request.description()));
        fields.add("assignees", null, support.people(context, request.assigneeIds()));
        fields.add("status", null, support.column(context, request.statusId()));
        fields.add("estimateMinutes", null, request.estimateMinutes());
        fields.add("labels", null, TaskProposals.joined(request.labels()));
        return new DescribedItem(new PreviewItem(request.title().strip(), fields.changes()),
                new DescribedItem.Expected(parent.getKey(), Map.of()),
                sources.task(context, parent.getId(), parentLabel), null);
    }

    @Override
    public Applied apply(AiToolContext context, Item item, Set<ConfirmationType> confirmed) {
        return support.applied(context, subtasks.create(context.user(), context.projectId(), item.parentTaskId(),
                request(item)));
    }

    private CreateSubtaskRequest request(Item item) {
        return support.valid(new CreateSubtaskRequest(item.title(), null, item.statusId(), item.estimateMinutes(),
                item.labels(), item.description(), item.assigneeIds()));
    }
}
