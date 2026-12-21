package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.project.services.ProjectLifecycleService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class ReopenProjectAction implements ManagementAction<ReopenProjectAction.Item, ReopenProjectAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item() { }
    private final ManagementSupport support;
    private final ProjectLifecycleService lifecycle;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "REOPEN_PROJECT"; }
    @Override public String name() { return "reopen_project"; }
    @Override public String description() { return "Reopen a completed or archived project. If archived from completed, restore then reopen to ACTIVE. No other write tools are offered in closed projects. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ARCHIVE_PROJECT; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }
    @Override public boolean permitsClosedProject() { return true; }
    @Override public boolean available(ProjectAccessResult access) {
        return access.can(requiredPermission()) && access.project().getLifecycleStatus()!=ProjectLifecycleState.ACTIVE
                && !access.project().getWorkspace().isArchived();
    }
    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var project=support.currentProject(c);
        return described(project.getKey(),project.getKey(),facts("status",project.getLifecycleStatus(),"archived from",
                project.getArchivedFrom()),support.project(c,project.getName()),null,change("state",
                project.getLifecycleStatus(),"ACTIVE"));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var project=support.currentProject(c);
        if(project.getLifecycleStatus()==ProjectLifecycleState.ARCHIVED) {
            boolean completed=project.getArchivedFrom()==ProjectLifecycleState.COMPLETED;
            lifecycle.restore(c.user(),c.projectId());
            if(completed) lifecycle.reopen(c.user(),c.projectId());
        } else lifecycle.reopen(c.user(),c.projectId());
        return applied(support.project(c,"Project"));
    }
}
