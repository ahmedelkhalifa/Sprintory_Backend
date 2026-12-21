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
import team.sprintory_backend.milestone.dto.MilestoneRequest;
import team.sprintory_backend.milestone.services.MilestoneService;
import java.time.LocalDate;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class EditMilestoneAction implements ManagementAction<EditMilestoneAction.Item, EditMilestoneAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long milestoneId, @NotBlank String name, @NotNull LocalDate targetDate,
            @ToolParam(required = false) String description) { }
    private final ManagementSupport support;
    private final MilestoneService milestones;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "EDIT_MILESTONE"; }
    @Override public String name() { return "edit_milestone"; }
    @Override public String description() { return "Edit a milestone. Supply its complete new name, target date and description; omit description only to clear it. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MILESTONE_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var old=support.milestone(c,i.milestoneId());
        return described(old.name(),old.name(),facts("name",old.name(),"target",old.targetDate(),"description",
                old.description()),support.milestoneSource(c,old),null,
                change("name",old.name(),i.name()),change("target date",old.targetDate(),i.targetDate()),
                        change("description",old.description(),i.description()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        return applied(support.milestoneSource(c,milestones.update(c.user(),i.milestoneId(),
                support.valid(new MilestoneRequest(i.name(),i.targetDate(),i.description())))));
    }
}
