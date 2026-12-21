package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.dependency.services.DependencyService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class RemoveDependencyAction implements ManagementAction<RemoveDependencyAction.Item, RemoveDependencyAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long blockerId, @NotNull @Positive Long blockedId) { }
    private final ManagementSupport support;
    private final DependencyService dependencies;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "REMOVE_DEPENDENCY"; }
    @Override public String name() { return "remove_dependency"; }
    @Override public String description() { return "Remove an existing blocks link using its two task ids. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.DEPENDENCY_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var from=support.task(c,i.blockerId());
        var to=support.task(c,i.blockedId());
        var link=dependencies.get(c.user(),
                i.blockerId()).blocks().stream().filter(x->x.task().id().equals(i.blockedId())).findFirst().orElseThrow(()->missing("Dependency"));
        return described(from.getKey()+" blocks "+to.getKey(),"Link "+link.id(),facts("link",link.id()),support.taskSource(c,
                from),null,change("dependency",from.getKey()+" blocks "+to.getKey(),"Removed"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        support.task(c,i.blockerId());
        support.task(c,i.blockedId());
        var link=dependencies.get(c.user(),
                i.blockerId()).blocks().stream().filter(x->x.task().id().equals(i.blockedId())).findFirst().orElseThrow(()->missing("Dependency"));
        dependencies.remove(c.user(),link.id());
        return applied(support.taskSource(c,support.task(c,i.blockerId())));
    }
}
