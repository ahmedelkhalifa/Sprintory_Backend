package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.AddProjectMembersRequest;
import team.sprintory_backend.project.services.ProjectService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class AddMemberAction implements ManagementAction<AddMemberAction.Item, AddMemberAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long userId) { }
    private final ManagementSupport support;
    private final ProjectService projects;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "ADD_PROJECT_MEMBERS"; }
    @Override public String name() { return "add_project_members"; }
    @Override public String description() { return "Add existing workspace members to the project. Find the id with find_workspace_members first. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_MEMBERS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var name=support.workspaceMember(c,i.userId());
        // Adding a member twice changes nothing, so it is refused like any other no-op card.
        if (support.isMember(c,i.userId())) throw new BadRequestException(name+" is already a member of this project.");
        return creation(name,support.project(c,"Members"),change("member",null,name));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        projects.addMembers(c.user(),c.projectId(),support.valid(new AddProjectMembersRequest(List.of(i.userId()))));
        return applied(support.project(c,"Members"));
    }
}
