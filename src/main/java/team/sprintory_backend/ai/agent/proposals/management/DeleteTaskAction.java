package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.task.services.TaskApiService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class DeleteTaskAction implements ManagementAction<DeleteTaskAction.Item, DeleteTaskAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId) { }
    private final ManagementSupport support;
    private final TaskApiService tasks;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "DELETE_TASK"; }
    @Override public String name() { return "delete_task"; }
    @Override public String description() { return "Delete one task and its subtasks. Typed task key confirmation required. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var t=support.task(c,i.taskId());
        var children=support.children(c,i.taskId());
        return described(t.getKey()+" "+t.getTitle(),t.getKey(),facts("title",t.getTitle(),"updated",t.getUpdatedAt(),
                "children",children),support.taskSource(c,t),t.getKey(),change("task",t.getKey()+" "+t.getTitle(),"Deleted"),
                change("subtasks",children,"Deleted"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        tasks.delete(c.user(),c.projectId(),i.taskId());
        return applied(support.project(c,"Deleted tasks"));
    }
}
