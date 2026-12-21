package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.ArchiveProjectRequest;
import team.sprintory_backend.project.services.ProjectLifecycleService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class ArchiveProjectAction implements ManagementAction<ArchiveProjectAction.Item, ArchiveProjectAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@ToolParam(required = false) String reason) { }
    private final ManagementSupport support;
    private final ProjectLifecycleService lifecycle;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "ARCHIVE_PROJECT"; }
    @Override public String name() { return "archive_project"; }
    @Override public String description() { return "Archive the current project. Typed project key required. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ARCHIVE_PROJECT; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var project=support.currentProject(c);
        return described(project.getKey(),project.getKey(),facts("status",project.getLifecycleStatus(),"open work",
                support.projectWork(c)),support.project(c,project.getName()),project.getKey(),change("state",
                project.getLifecycleStatus(),"ARCHIVED"),change("open tasks affected",null,support.openTaskCount(c)),
                change("reason",null,i.reason()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        lifecycle.archive(c.user(),c.projectId(),support.valid(new ArchiveProjectRequest(i.reason())));
        return applied(support.project(c,"Project"));
    }
}
