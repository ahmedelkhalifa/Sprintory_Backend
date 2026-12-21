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
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.services.SprintService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class MoveSprintTasksAction implements ManagementAction<MoveSprintTasksAction.Item, MoveSprintTasksAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @ToolParam(required = false) Long sprintId,
            @ToolParam(required = false) Long afterTaskId) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "MOVE_SPRINT_TASKS"; }
    @Override public String name() { return "move_sprint_tasks"; }
    @Override public String description() { return "Add or remove sprint tasks. Omit sprintId for backlog; optional afterTaskId is the position anchor. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var t=support.task(c,i.taskId());
        if(i.sprintId()!=null) support.sprint(c,i.sprintId());
        if(i.afterTaskId()!=null) support.task(c,i.afterTaskId());
        return described(t.getKey(),t.getKey(),facts("sprint",t.getSprint()==null?null:t.getSprint().getId(),"position",
                t.getSprintPosition()),support.taskSource(c,t),null,
                change("sprint",t.getSprint()==null?"Backlog":t.getSprint().getName(),
                        i.sprintId()==null?"Backlog":support.sprint(c,i.sprintId()).name()),change("after task",null,i.afterTaskId()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        sprints.move(c.user(),c.projectId(),support.valid(new MoveSprintTaskRequest(i.taskId(),i.sprintId(),i.afterTaskId())));
        return applied(support.taskSource(c,support.task(c,i.taskId())));
    }
}
