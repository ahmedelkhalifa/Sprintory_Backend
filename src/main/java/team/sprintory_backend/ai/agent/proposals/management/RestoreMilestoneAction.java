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
public class RestoreMilestoneAction implements ManagementAction<RestoreMilestoneAction.Item, RestoreMilestoneAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long milestoneId) { }
    private final ManagementSupport support;
    private final MilestoneService milestones;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "RESTORE_MILESTONE"; }
    @Override public String name() { return "restore_milestone"; }
    @Override public String description() { return "Restore a deleted milestone using its id from find_deleted_milestones. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MILESTONE_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        String name=support.deletedMilestone(c,i.milestoneId());
        return described(name,name,facts("deleted",name),support.project(c,"Milestones"),null,change("state","Deleted","Restored"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        return applied(support.milestoneSource(c,milestones.restore(c.user(),i.milestoneId())));
    }
}
