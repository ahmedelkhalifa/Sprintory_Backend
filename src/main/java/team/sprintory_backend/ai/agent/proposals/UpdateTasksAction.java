package team.sprintory_backend.ai.agent.proposals;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.dto.UpdateSubtaskRequest;
import team.sprintory_backend.task.dto.UpdateTaskRequest;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.SubtaskService;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Changes to existing tasks and subtasks: edit, assign, prioritize, move on the board, sprint and milestone
 * (docs/ai-docs.md §15.4). A null field stays unchanged.
 */
@Component
@RequiredArgsConstructor
public class UpdateTasksAction implements ProposalAction<UpdateTasksAction.Item> {

    /** Fields that can be emptied. ESTIMATE is the story points of a task and the time estimate of a subtask. */
    public enum Clear { DESCRIPTION, ESTIMATE, DATES, SPRINT, MILESTONE }

    /** {@code assigneeIds} is the complete new list; {@code description} is rich text. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(Long taskId, String title, TaskType type, TaskPriority priority, Long statusId,
                       String description, List<Long> assigneeIds, Integer estimate, Integer estimateMinutes,
                       List<String> labels, LocalDate startDate, LocalDate dueDate, Long sprintId,
                       Long milestoneId, Set<Clear> clear) {

        boolean clears(Clear field) {
            return clear != null && clear.contains(field);
        }

        boolean changesSprint() {
            return sprintId != null || clears(Clear.SPRINT);
        }

        boolean changesMilestone() {
            return milestoneId != null || clears(Clear.MILESTONE);
        }
    }

    private final TaskApiService tasks;
    private final SubtaskService subtasks;
    private final TaskProposals support;
    private final AiSources sources;

    @Override public String type() { return "UPDATE_TASKS"; }
    @Override public Class<Item> itemType() { return Item.class; }

    @Override
    public String summary(List<DescribedItem> items) {
        return items.size() == 1 ? "Change " + items.get(0).preview().label() : "Change " + items.size() + " tasks";
    }

    @Override
    public DescribedItem describe(AiToolContext context, Item item) {
        Task task = support.task(context, item.taskId());
        requireFieldsOfItsKind(task, item);
        if (task.getParent() == null) taskRequest(item, Set.of());
        else subtaskRequest(item);

        FieldChanges fields = new FieldChanges();
        if (item.title() != null) fields.add("title", task.getTitle(), item.title().strip());
        if (item.type() != null) fields.add("type", task.getType(), item.type());
        if (item.priority() != null) fields.add("priority", task.getPriority(), item.priority());
        if (item.statusId() != null) {
            fields.add("status", task.getStatus().getId(), item.statusId(),
                    task.getStatus().getName(), support.column(context, item.statusId()));
        }
        if (item.description() != null || item.clears(Clear.DESCRIPTION)) {
            fields.add("description", task.getDescription(), item.description(),
                    support.plainText(task.getDescription()), support.plainText(item.description()));
        }
        if (item.assigneeIds() != null) {
            List<Long> current = task.orderedAssignees().stream().map(User::getId).toList();
            List<Long> proposed = item.assigneeIds().stream().distinct().sorted().toList();
            fields.add("assignees", current, proposed,
                    support.people(context, current), support.people(context, proposed));
        }
        if (item.estimate() != null || (item.clears(Clear.ESTIMATE) && task.getParent() == null)) {
            fields.add("estimate", task.getEstimate(), item.estimate());
        }
        if (item.estimateMinutes() != null || (item.clears(Clear.ESTIMATE) && task.getParent() != null)) {
            fields.add("estimateMinutes", task.getEstimateMinutes(), item.estimateMinutes());
        }
        if (item.labels() != null) {
            fields.add("labels", TaskProposals.joined(task.getLabels()), TaskProposals.joined(item.labels()));
        }
        if (item.startDate() != null || item.dueDate() != null || item.clears(Clear.DATES)) {
            fields.add("startDate", task.getStartDate(), item.startDate());
            fields.add("dueDate", task.getDueDate(), item.dueDate());
        }
        if (item.changesSprint()) {
            Long current = task.getSprint() == null ? null : task.getSprint().getId();
            fields.add("sprint", current, item.sprintId(),
                    support.sprint(context, current), support.sprint(context, item.sprintId()));
        }
        if (item.changesMilestone()) {
            Long current = task.getMilestone() == null ? null : task.getMilestone().getId();
            fields.add("milestone", current, item.milestoneId(),
                    support.milestone(context, current), support.milestone(context, item.milestoneId()));
        }
        String label = task.getKey() + " " + task.getTitle();
        return new DescribedItem(new PreviewItem(label, fields.changes()),
                new DescribedItem.Expected(task.getKey(), fields.current()),
                sources.task(context, task.getId(), label), null);
    }

    @Override
    public Applied apply(AiToolContext context, Item item, Set<ConfirmationType> confirmed) {
        Task parent = support.task(context, item.taskId()).getParent();
        if (parent != null) {
            return support.applied(context, subtasks.update(context.user(), context.projectId(), parent.getId(),
                    item.taskId(), subtaskRequest(item)));
        }
        TaskResponse saved = tasks.update(context.user(), context.projectId(), item.taskId(),
                taskRequest(item, confirmed));
        if (item.changesSprint()) support.moveToSprint(context, item.taskId(), item.sprintId());
        if (item.changesMilestone()) support.setMilestone(context, item.taskId(), item.milestoneId());
        return support.applied(context, saved);
    }

    /** The fields no service would refuse, because the normal requests do not have them together. */
    private static void requireFieldsOfItsKind(Task task, Item item) {
        if (task.getParent() == null && item.estimateMinutes() != null) {
            throw new BadRequestException("Only subtasks have a time estimate. Use story points for "
                    + task.getKey() + ".");
        }
        if (task.getParent() != null && (item.type() != null || item.priority() != null || item.estimate() != null
                || item.startDate() != null || item.dueDate() != null || item.clears(Clear.DATES)
                || item.changesSprint() || item.changesMilestone())) {
            throw new BadRequestException(task.getKey() + " is a subtask. Only its title, status, description, "
                    + "assignees, time estimate and labels can be changed.");
        }
        if ((item.sprintId() != null && item.clears(Clear.SPRINT))
                || (item.milestoneId() != null && item.clears(Clear.MILESTONE))) {
            throw new BadRequestException("A field cannot be set and cleared together.");
        }
    }

    private UpdateTaskRequest taskRequest(Item item, Set<ConfirmationType> confirmed) {
        return support.valid(new UpdateTaskRequest(item.title(), item.type(), item.priority(), item.statusId(), null,
                item.estimate(), item.labels(), item.description(), false, item.clears(Clear.ESTIMATE),
                item.clears(Clear.DESCRIPTION), confirmed.contains(ConfirmationType.OPEN_SUBTASKS),
                confirmed.contains(ConfirmationType.BLOCKED_TASK), item.startDate(), item.dueDate(),
                item.clears(Clear.DATES), confirmed.contains(ConfirmationType.SCHEDULE_CONFLICT),
                item.assigneeIds()));
    }

    private UpdateSubtaskRequest subtaskRequest(Item item) {
        return support.valid(new UpdateSubtaskRequest(item.title(), null, item.statusId(), item.estimateMinutes(),
                false, item.clears(Clear.ESTIMATE), item.labels(), item.description(),
                item.clears(Clear.DESCRIPTION), item.assigneeIds()));
    }
}
