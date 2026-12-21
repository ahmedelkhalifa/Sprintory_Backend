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
public class RestoreTaskAction implements ManagementAction<RestoreTaskAction.Item, RestoreTaskAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId) { }
    private final ManagementSupport support;
    private final TaskApiService tasks;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "RESTORE_TASK"; }
    @Override public String name() { return "restore_task"; }
    @Override public String description() { return "Restore one or more deleted tasks by id from find_deleted_tasks. No typed confirmation. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.EDIT_TASKS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var label=support.deletedTask(c,i.taskId());
        return described(label,label,facts("deleted",label),support.project(c,"Deleted tasks"),null,change("state","Deleted",
                "Restored"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var t=tasks.restore(c.user(),c.projectId(),i.taskId());
        return applied(support.taskSource(c,support.task(c,t.id())));
    }
}
