package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Choice;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.CompleteProjectRequest;
import team.sprintory_backend.project.services.ProjectLifecycleService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CompleteProjectAction implements ManagementAction<CompleteProjectAction.Item, CompleteProjectAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@ToolParam(required = false) CompleteProjectRequest.OpenTasks openTasks,
            @ToolParam(required = false) String lessonsLearned) { }
    private final ManagementSupport support;
    private final ProjectLifecycleService lifecycle;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "COMPLETE_PROJECT"; }
    @Override public String name() { return "complete_project"; }
    @Override public String description() { return "Complete the project. If not specified, the card asks whether to leave open tasks open or close them as won't do. Typed project key required. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ARCHIVE_PROJECT; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var project = support.currentProject(c);
        var item = described(project.getKey(), project.getKey(), facts("status", project.getLifecycleStatus(),
                "open work", support.projectWork(c)), support.project(c,project.getName()), project.getKey(),
                change("state",project.getLifecycleStatus(),"COMPLETED"), change("open tasks",support.openTaskCount(c),
                        i.openTasks()==null?"Choose on card":i.openTasks()), change("lessons learned",null,i.lessonsLearned()));
        return i.openTasks() == null ? withInputs(item,List.of(select("openTasks", "Open tasks", List.of(
                new Choice("LEAVE_OPEN","Leave open"), new Choice("CLOSE_AS_WONT_DO","Close as won't do"))))) : item;
    }
    @Override public Item resolveInputs(Item i, Map<String,String> inputs) {
        return i.openTasks() == null ? new Item(CompleteProjectRequest.OpenTasks.valueOf(inputs.get("openTasks")),
                i.lessonsLearned()) : i;
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        lifecycle.complete(c.user(),c.projectId(),support.valid(new CompleteProjectRequest(i.openTasks(),i.lessonsLearned())));
        return applied(support.project(c,"Project"));
    }
}
