package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.sprint.dto.CancelSprintRequest;
import team.sprintory_backend.sprint.services.SprintService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class CancelSprintAction implements ManagementAction<CancelSprintAction.Item, CancelSprintAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long sprintId, @ToolParam(required = false) @Size(max=1000) String reason) { }
    private final ManagementSupport support;
    private final SprintService sprints;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "CANCEL_SPRINT"; }
    @Override public String name() { return "cancel_sprint"; }
    @Override public String description() { return "Cancel the active sprint. Use a reason only if the user supplied one; otherwise the card asks. Typed sprint-name confirmation is mandatory. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.CANCEL_SPRINTS; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public boolean scrumOnly() { return true; }
    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var s=support.sprint(c,i.sprintId());
        var close=sprints.closePreview(c.user(),i.sprintId());
        var item = described(s.name(), s.name(), facts("status", s.status(), "name", s.name(), "tasks", s.taskIds(),
                "unfinished", close.unfinished().stream().map(x -> x.taskId()+":"+x.statusName()).toList()),
                support.sprintSource(c,s), s.name(), change("status",s.status(),"CANCELLED"),
                change("reason",null,i.reason()==null || i.reason().isBlank()?"Enter on card":i.reason()),
                change("unfinished tasks",close.unfinishedCount(),"Backlog"));
        return i.reason() == null || i.reason().isBlank()
                ? withInputs(item, List.of(text("reason", "Cancellation reason", 1000))) : item;
    }
    @Override public Item resolveInputs(Item i, Map<String,String> inputs) {
        return new Item(i.sprintId(), inputs.getOrDefault("reason", i.reason()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        var result=sprints.cancel(c.user(),i.sprintId(),support.valid(new CancelSprintRequest(i.reason())));
        return applied(support.sprintSource(c,result.sprint()));
    }
}
