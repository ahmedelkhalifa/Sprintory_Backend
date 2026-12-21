package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.milestone.services.MilestoneService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class DeleteMilestoneAction implements ManagementAction<DeleteMilestoneAction.Item, DeleteMilestoneAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long milestoneId) { }
    private final ManagementSupport support;
    private final MilestoneService milestones;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "DELETE_MILESTONE"; }
    @Override public String name() { return "delete_milestone"; }
    @Override public String description() { return "Delete one milestone. Tasks are unlinked; typed milestone-name confirmation is mandatory. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MILESTONE_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var s=support.milestone(c,i.milestoneId());
        return described(s.name(),s.name(),facts("name",s.name(),"target",s.targetDate(),"description",s.description(),
                "progress",s.progress()),support.milestoneSource(c,s),s.name(),change("milestone",s.name(),"Deleted"),
                change("linked tasks",s.progress().totalTasks(),"Unlinked"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        milestones.delete(c.user(),i.milestoneId());
        return applied(support.project(c,"Milestones"));
    }
}
