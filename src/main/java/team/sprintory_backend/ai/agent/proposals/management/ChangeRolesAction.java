package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.audit.models.AuditTarget;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class ChangeRolesAction implements ManagementAction<ChangeRolesAction.Item, ChangeRolesAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long userId, @NotEmpty Set<@NotNull ProjectRole> roles) { }
    private final ManagementSupport support;
    private final ProjectService projects;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "SET_PROJECT_ROLES"; }
    @Override public String name() { return "set_project_roles"; }
    @Override public String description() { return "Replace the complete project role set for a member. Preserve other roles unless asked to remove them. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_ROLES; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var member=support.member(c,i.userId());
        String name=AuditTarget.displayName(member.getUser());
        return described(name,"Member "+i.userId(),facts("roles",roles(member.getRoles())),support.project(c,"Members"),null,
                change("roles",roles(member.getRoles()),roles(i.roles())));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        projects.setRoles(c.user(),c.projectId(),i.userId(),i.roles());
        return applied(support.project(c,"Members"));
    }
}
