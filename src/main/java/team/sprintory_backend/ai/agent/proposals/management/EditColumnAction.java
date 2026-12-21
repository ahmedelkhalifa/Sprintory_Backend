package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.UpdateBoardColumnRequest;
import team.sprintory_backend.project.services.ProjectBoardService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class EditColumnAction implements ManagementAction<EditColumnAction.Item, EditColumnAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotNull @Positive Long columnId, @ToolParam(required = false) String name,
            @ToolParam(required = false) BoardColumnCategory category, @ToolParam(required = false) Integer wipLimit,
            @ToolParam(required = false) Boolean clearWipLimit) { }
    private final ManagementSupport support;
    private final ProjectBoardService board;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "EDIT_BOARD_COLUMN"; }
    @Override public String name() { return "edit_board_column"; }
    @Override public String description() { return "Rename a board column, change category or set or clear its Kanban WIP limit. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.CONFIGURE_BOARD; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var old=support.column(c,i.columnId());
        return described(old.name(),old.name(),facts("name",old.name(),"category",old.category(),"limit",old.wipLimit()),
                support.project(c,"Board"),null,change("name",old.name(),i.name()==null?old.name():i.name()),
                change("category",old.category(),i.category()==null?old.category():i.category()),change("WIP limit",
                old.wipLimit(),Boolean.TRUE.equals(i.clearWipLimit())?null:i.wipLimit()==null?old.wipLimit():i.wipLimit()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        board.update(c.user(),c.projectId(),i.columnId(),support.valid(new UpdateBoardColumnRequest(i.name(),i.category(),
                i.wipLimit(),i.clearWipLimit())));
        return applied(support.project(c,"Board"));
    }
}
