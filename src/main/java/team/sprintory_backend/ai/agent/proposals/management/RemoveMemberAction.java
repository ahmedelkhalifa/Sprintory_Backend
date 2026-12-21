package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectService;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class RemoveMemberAction implements ManagementAction<RemoveMemberAction.Item, RemoveMemberAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long userId) { }
    private final ManagementSupport support;
    private final ProjectService projects;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "REMOVE_PROJECT_MEMBER"; }
    @Override public String name() { return "remove_project_member"; }
    @Override public String description() { return "Remove one project member. Typed member name confirmation required. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.MANAGE_MEMBERS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        if(c.user().getId().equals(i.userId())) throw new BadRequestException("Remove your own membership using the Members screen.");
        var member=support.member(c,i.userId());
        String name=AuditTarget.displayName(member.getUser());
        return described(name,"Member "+i.userId(),facts("name",name,"roles",roles(member.getRoles()),"tasks",
                support.assignedTasks(c,i.userId())),support.project(c,"Members"),name,change("membership",
                roles(member.getRoles()),"Removed"),change("assigned tasks",support.assignedTasks(c,i.userId()).size(),
                "Unassigned"),change("allocations and feeds",null,"Ended or removed"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        projects.removeMember(c.user(),c.projectId(),i.userId());
        return applied(support.project(c,"Members"));
    }
}
