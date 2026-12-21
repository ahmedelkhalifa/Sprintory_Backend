package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.proposals.ProposalText;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.retro.dto.RetroItemRequest;
import team.sprintory_backend.retro.models.RetroColumn;
import team.sprintory_backend.retro.models.Retrospective;
import team.sprintory_backend.retro.services.RetroService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class AddRetroCardAction implements ManagementAction<AddRetroCardAction.Item, AddRetroCardAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long retroId, @NotNull RetroColumn column, @NotBlank String body) { }
    private final ManagementSupport support;
    private final RetroService retros;
    private final ProposalText text;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "ADD_RETRO_CARDS"; }
    @Override public String name() { return "add_retro_cards"; }
    @Override public String description() { return "Add cards to an open retrospective from get_retrospective. Body is plain text. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.RETRO_CONTRIBUTE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var r=support.retro(c,i.retroId());
        return creation(r.title(),support.project(c,r.title()),change("column",null,i.column()),change("card",null,i.body()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.retro(c,i.retroId());
        retros.addItem(c.user(),i.retroId(),support.valid(new RetroItemRequest(i.column(),text.toRichText(c,i.body()))));
        return applied(support.project(c,"Retrospective"));
    }
}
