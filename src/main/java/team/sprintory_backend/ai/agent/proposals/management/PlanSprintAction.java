package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.dto.SprintRequest;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class PlanSprintAction implements ManagementAction<PlanSprintAction.Item, PlanSprintAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotBlank String name, @NotBlank String goal, @ToolParam(required = false) LocalDate startDate,
            @ToolParam(required = false) LocalDate endDate, @ToolParam(required = false) Integer capacity,
            @ToolParam(required = false) @Size(max=19) List<@NotNull @Positive Long> taskIds,
            @ToolParam(required = false) @Min(1) @Max(19) Integer highestPriorityCount) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "PLAN_SPRINT"; }
    @Override public String name() { return "plan_sprint"; }
    @Override public String description() { return "Create a planned Scrum sprint and optionally move selected backlog tasks into it. Use taskIds for a specific selection or highestPriorityCount for highest current priority backlog tasks. If dates are omitted, use the normal next sprint dates. Ask for the goal if missing. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) {
        single(items);
        Item item = support.valid(items.get(0));
        support.authorize(c, this);
        if (item.highestPriorityCount() != null && item.taskIds() != null && !item.taskIds().isEmpty()) {
            throw new BadRequestException("Choose explicit tasks or a highest-priority count, not both.");
        }
        List<Long> ids = item.highestPriorityCount() == null
                ? item.taskIds() : support.highestBacklog(c, item.highestPriorityCount());
        if (item.highestPriorityCount() != null && ids.size() < item.highestPriorityCount()) {
            throw new BadRequestException("Only " + ids.size() + " open backlog tasks are available.");
        }
        List<LocalDate> dates = sprints.previewCreateDates(c.user(), c.projectId(), item.startDate(), item.endDate());
        return List.of(new Item(item.name(), item.goal(), dates.get(0), dates.get(1), item.capacity(), ids, null));
    }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        List<Long> ids = i.taskIds()==null?List.of():i.taskIds();
        if (new HashSet<>(ids).size() != ids.size()) throw new BadRequestException("Each sprint task may appear once.");
        List<String> labels = new ArrayList<>();
        for (Long id:ids) {
            Task task=support.task(c,id);
            if(task.getParent()!=null || task.getSprint()!=null) throw new BadRequestException("Choose top-level backlog tasks.");
            labels.add(task.getKey() + " " + task.getTitle());
        }
        return described(i.name(), "New sprint plan", facts("tasks", ids.stream().map(id -> support.task(c,
                id).getKey()+":"+support.task(c,id).getPriority()+":"+support.task(c,id).getBacklogRank()).toList()), null, null,
                change("name",null,i.name()),change("goal",null,i.goal()),change("start",null,i.startDate()),change("end",
                        null,i.endDate()),change("capacity",null,i.capacity()),change("tasks",null,labels));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var sprint=sprints.create(c.user(),c.projectId(),support.valid(new SprintRequest(i.name(),i.goal(),i.capacity(),
                i.startDate(),i.endDate())));
        Long after=null;
        for(Long id:i.taskIds()==null?List.<Long>of():i.taskIds()) {
            sprints.move(c.user(),c.projectId(),new MoveSprintTaskRequest(id,sprint.id(),after));
            after=id;
        }
        return applied(support.sprintSource(c,sprint));
    }
}
