package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.retro.models.Retrospective;
import team.sprintory_backend.retro.services.RetroService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CloseRetroAction implements ManagementAction<CloseRetroAction.Item, CloseRetroAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long retroId) { }
    private final ManagementSupport support;
    private final RetroService retros;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "CLOSE_RETRO"; }
    @Override public String name() { return "close_retro"; }
    @Override public String description() { return "Close an open retrospective from get_retrospective. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.RETRO_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var r=support.retro(c,i.retroId());
        return described(r.title(),r.title(),facts("status",r.status(),"cards",r.items().stream().map(x->x.id()).toList(),
                "actions",r.actions().stream().map(x->x.id()).toList()),support.project(c,r.title()),null,change("status",
                r.status(),"CLOSED"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.retro(c,i.retroId());
        retros.close(c.user(),i.retroId());
        return applied(support.project(c,"Retrospective"));
    }
}
