package team.sprintory_backend.ai.agent.proposals;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** New top-level tasks, optionally in a sprint or milestone (docs/ai-docs.md §14.4). */
@Component
@RequiredArgsConstructor
public class CreateTasksAction implements ProposalAction<CreateTasksAction.Item> {

    /** {@code description} is rich text, as the task API takes it. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(String title, TaskType type, TaskPriority priority, String description,
                       List<Long> assigneeIds, Integer estimate, List<String> labels, LocalDate startDate,
                       LocalDate dueDate, Long sprintId, Long milestoneId) { }

    private final TaskApiService tasks;
    private final TaskProposals support;

    @Override public String type() { return "CREATE_TASKS"; }
    @Override public Class<Item> itemType() { return Item.class; }

    @Override
    public String summary(List<DescribedItem> items) {
        return items.size() == 1 ? "Create " + items.get(0).preview().label() : "Create " + items.size() + " tasks";
    }

    @Override
    public DescribedItem describe(AiToolContext context, Item item) {
        CreateTaskRequest request = request(item);
        FieldChanges fields = new FieldChanges();
        fields.add("title", null, request.title().strip());
        fields.add("type", null, request.type());
        fields.add("priority", null, request.priority());
        fields.add("description", null, support.plainText(request.description()));
        fields.add("assignees", null, support.people(context, request.assigneeIds()));
        fields.add("estimate", null, request.estimate());
        fields.add("labels", null, TaskProposals.joined(request.labels()));
        fields.add("startDate", null, request.startDate());
        fields.add("dueDate", null, request.dueDate());
        fields.add("sprint", null, support.sprint(context, item.sprintId()));
        fields.add("milestone", null, support.milestone(context, item.milestoneId()));
        return new DescribedItem(new PreviewItem(request.title().strip(), fields.changes()),
                DescribedItem.Expected.NOTHING, null, null);
    }

    @Override
    public Applied apply(AiToolContext context, Item item, Set<ConfirmationType> confirmed) {
        TaskResponse task = tasks.create(context.user(), context.projectId(), request(item));
        if (item.sprintId() != null) support.moveToSprint(context, task.id(), item.sprintId());
        if (item.milestoneId() != null) support.setMilestone(context, task.id(), item.milestoneId());
        return support.applied(context, task);
    }

    private CreateTaskRequest request(Item item) {
        return support.valid(new CreateTaskRequest(item.title(), item.type(), item.priority(), null,
                item.estimate(), item.labels(), item.description(), item.startDate(), item.dueDate(),
                item.assigneeIds()));
    }
}
