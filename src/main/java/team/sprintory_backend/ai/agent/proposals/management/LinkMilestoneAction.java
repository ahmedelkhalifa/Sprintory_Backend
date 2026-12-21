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
import team.sprintory_backend.milestone.dto.TaskMilestoneRequest;
import team.sprintory_backend.milestone.services.MilestoneService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class LinkMilestoneAction implements ManagementAction<LinkMilestoneAction.Item, LinkMilestoneAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long taskId, @ToolParam(required = false) Long milestoneId) { }
    private final ManagementSupport support;
    private final MilestoneService milestones;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "LINK_MILESTONE_TASKS"; }
    @Override public String name() { return "link_milestone_tasks"; }
    @Override public String description() { return "Link tasks to a milestone; omit milestoneId to unlink. One item per task. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MILESTONE_LINK; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var t=support.task(c,i.taskId());
        var dest=i.milestoneId()==null?null:support.milestone(c,i.milestoneId());
        return described(t.getKey(),t.getKey(),facts("milestone",t.getMilestone()==null?null:t.getMilestone().getId()),
                support.taskSource(c,t),null,
                change("milestone",t.getMilestone()==null?null:t.getMilestone().getName(),dest==null?null:dest.name()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        milestones.setTaskMilestone(c.user(),i.taskId(),new TaskMilestoneRequest(i.milestoneId()));
        return applied(support.taskSource(c,support.task(c,i.taskId())));
    }
}
