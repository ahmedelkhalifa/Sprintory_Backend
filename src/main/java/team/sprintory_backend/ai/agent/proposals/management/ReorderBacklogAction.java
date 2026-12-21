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
import team.sprintory_backend.task.dto.ReorderBacklogRequest;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class ReorderBacklogAction implements ManagementAction<ReorderBacklogAction.Item, ReorderBacklogAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @NotNull Position position, @ToolParam(required = false) Long anchorTaskId) { }
    private final ManagementSupport support;
    private final TaskApiService tasks;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "REORDER_BACKLOG"; }
    @Override public String name() { return "reorder_backlog"; }
    @Override public String description() { return "Move backlog tasks TOP, BOTTOM, BEFORE or AFTER an anchor task id. Put related moves in one call, in desired order. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_BACKLOG; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }

    public enum Position { TOP, BOTTOM, BEFORE, AFTER }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) {
        List<Item> result = new ArrayList<>();
        Long previousTop = null;
        for (Item item : items) {
            if (item.position()==Position.TOP) {
                result.add(previousTop==null?item:new Item(item.taskId(), Position.AFTER, previousTop));
                previousTop=item.taskId();
            } else result.add(item);
        }
        return result;
    }
    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var task = support.task(c, i.taskId());
        var order = support.backlog(c);
        if (order.stream().noneMatch(t -> t.getId().equals(i.taskId()))) throw missing("Backlog task");
        if (i.anchorTaskId() != null && order.stream().noneMatch(t -> t.getId().equals(i.anchorTaskId()))) throw missing("Backlog anchor");
        if ((i.position() == Position.BEFORE || i.position() == Position.AFTER) && i.anchorTaskId() == null)
            throw new BadRequestException("BEFORE and AFTER need an anchor task.");
        return described(task.getKey(), task.getKey(), facts("order", order.stream().map(Task::getId).toList()),
                support.taskSource(c, task), null, change("position", order.indexOf(task) + 1,
                        i.position()+" "+(i.anchorTaskId()==null?"":support.task(c,i.anchorTaskId()).getKey())));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var order = support.backlog(c).stream().map(Task::getId).filter(id -> !id.equals(i.taskId())).toList();
        Long after = switch (i.position()) {
            case TOP -> null;
            case BOTTOM -> order.isEmpty() ? null : order.get(order.size()-1);
            case AFTER -> { if (!order.contains(i.anchorTaskId())) throw missing("Backlog anchor");
            yield i.anchorTaskId(); }
            case BEFORE -> { int index=order.indexOf(i.anchorTaskId());
            if(index<0) throw missing("Backlog anchor");
            yield index==0?null:order.get(index-1); }
        };
        tasks.moveInBacklog(c.user(), c.projectId(), i.taskId(), new ReorderBacklogRequest(after));
        return applied(support.taskSource(c, support.task(c, i.taskId())));
    }
}
