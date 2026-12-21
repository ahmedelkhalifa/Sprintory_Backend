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
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.DeleteBoardColumnRequest;
import team.sprintory_backend.project.services.ProjectBoardService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class DeleteColumnAction implements ManagementAction<DeleteColumnAction.Item, DeleteColumnAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long columnId, @ToolParam(required = false) Long targetColumnId) { }
    private final ManagementSupport support;
    private final ProjectBoardService board;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "DELETE_BOARD_COLUMN"; }
    @Override public String name() { return "delete_board_column"; }
    @Override public String description() { return "Delete one column. If the column has tasks and the user has not picked a target, the card asks. Typed column name required. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.CONFIGURE_BOARD; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var old=support.column(c,i.columnId());
        var target=i.targetColumnId()==null?null:support.column(c,i.targetColumnId());
        long affected = old.taskCount() + old.subtaskCount();
        var options = support.columns(c).stream().filter(x -> !x.id().equals(old.id()))
                .map(x -> new Choice(x.id().toString(), x.name())).toList();
        var item = described(old.name(), old.name(), facts("name", old.name(), "category", old.category(),
                "tasks", support.columnOccupants(c,i.columnId()), "target", target==null?null:target.id(),
                "target name", target==null?null:target.name(), "target category", target==null?null:target.category(),
                "options", options), support.project(c,"Board"), old.name(),
                change("column",old.name(),"Deleted"), change("tasks and subtasks", affected,
                        target==null?(affected>0?"Choose target on card":"None"):target.name()));
        return target == null && affected > 0
                ? withInputs(item, List.of(select("targetColumnId", "Target column", options))) : item;
    }
    @Override public Item resolveInputs(Item i, Map<String,String> inputs) {
        return inputs.containsKey("targetColumnId") ? new Item(i.columnId(), Long.valueOf(inputs.get("targetColumnId"))) : i;
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        board.delete(c.user(),c.projectId(),i.columnId(),support.valid(new DeleteBoardColumnRequest(i.targetColumnId(),
                confirmed.contains(ConfirmationType.OPEN_SUBTASKS))));
        return applied(support.project(c,"Board"));
    }
}
