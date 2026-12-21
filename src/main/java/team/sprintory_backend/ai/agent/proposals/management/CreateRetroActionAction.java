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
import team.sprintory_backend.retro.dto.RetroActionRequest;
import team.sprintory_backend.retro.services.RetroService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CreateRetroActionAction implements ManagementAction<CreateRetroActionAction.Item, CreateRetroActionAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long retroId, @NotBlank String title, @NotNull @Positive Long ownerId,
            @ToolParam(required = false) Long itemId, @ToolParam(required = false) Long sprintId) { }
    private final ManagementSupport support;
    private final RetroService retros;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "CREATE_RETRO_ACTIONS"; }
    @Override public String name() { return "create_retro_actions"; }
    @Override public String description() { return "Create a retrospective action item (use get_retrospective for its id) assigned to a member, in backlog or a planned sprint. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.RETRO_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var r=support.retro(c,i.retroId());
        var owner=support.workspaceMember(c,i.ownerId());
        if(i.sprintId()!=null) support.sprint(c,i.sprintId());
        return creation(i.title(),support.project(c,r.title()),change("title",null,i.title()),change("owner",null,owner),
                change("card",null,i.itemId()),change("sprint",null,i.sprintId()==null?"Backlog":support.sprint(c,
                i.sprintId()).name()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.retro(c,i.retroId());
        var r=retros.createAction(c.user(),i.retroId(),support.valid(new RetroActionRequest(i.title(),i.ownerId(),i.itemId(),
                i.sprintId())));
        return applied(support.taskSource(c,support.task(c,r.task().id())));
    }
}
