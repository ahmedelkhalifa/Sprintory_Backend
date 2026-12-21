package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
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
public class OpenRetroAction implements ManagementAction<OpenRetroAction.Item, OpenRetroAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long sprintId,
            @ToolParam(required = false) @Size(max=19) List<@NotNull @Valid Card> cards) { }
    private final ManagementSupport support;
    private final RetroService retros;
    private final ProposalText text;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "OPEN_RETRO"; }
    @Override public String name() { return "open_retro"; }
    @Override public String description() { return "Open the retrospective of an ended sprint and optionally add cards together. Card body is plain text. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.RETRO_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }
    public record Card(@NotNull RetroColumn column, @NotBlank String body) { }
    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var s=support.sprint(c,i.sprintId());
        return described(s.name(),s.name(),facts("status",s.status(),"retro",s.retroId()),support.sprintSource(c,s),null,
                change("retrospective",s.retroId(),"Open"),change("cards",null,i.cards()==null?List.of():i.cards()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.sprint(c,i.sprintId());
        var r=retros.open(c.user(),i.sprintId()).retro();
        for(Card card:i.cards()==null?List.<Card>of():i.cards()) retros.addItem(c.user(),r.id(),
                support.valid(new RetroItemRequest(card.column(),text.toRichText(c,card.body()))));
        return applied(support.project(c,"Retrospective "+r.title()));
    }
}
