package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.dependency.dto.DependencyCreateRequest;
import team.sprintory_backend.dependency.services.DependencyService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class AddDependencyAction implements ManagementAction<AddDependencyAction.Item, AddDependencyAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long blockerId, @NotNull @Positive Long blockedId) { }
    private final ManagementSupport support;
    private final DependencyService dependencies;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "ADD_DEPENDENCY"; }
    @Override public String name() { return "add_dependency"; }
    @Override public String description() { return "Add blocks links: blocker must finish before blocked task. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.DEPENDENCY_MANAGE; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var from=support.task(c,i.blockerId());
        var to=support.task(c,i.blockedId());
        return creation(from.getKey()+" blocks "+to.getKey(),support.taskSource(c,from),change("dependency",null,
                from.getKey()+" blocks "+to.getKey()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        dependencies.add(c.user(),i.blockerId(),support.valid(new DependencyCreateRequest(i.blockerId(),i.blockedId())));
        return applied(support.taskSource(c,support.task(c,i.blockerId())));
    }
}
