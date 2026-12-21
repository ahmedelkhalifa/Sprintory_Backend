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
import team.sprintory_backend.project.dto.CreateBoardColumnRequest;
import team.sprintory_backend.project.services.ProjectBoardService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class AddColumnAction implements ManagementAction<AddColumnAction.Item, AddColumnAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotBlank String name, @NotNull BoardColumnCategory category,
            @ToolParam(required = false) Long afterColumnId) { }
    private final ManagementSupport support;
    private final ProjectBoardService board;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "ADD_BOARD_COLUMN"; }
    @Override public String name() { return "add_board_column"; }
    @Override public String description() { return "Add board columns with a category and optional preceding column. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.CONFIGURE_BOARD; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        if(i.afterColumnId()!=null) support.column(c,i.afterColumnId());
        return creation(i.name(),support.project(c,"Board"),change("name",null,i.name()),change("category",null,
                i.category()),change("after",null,i.afterColumnId()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        board.add(c.user(),c.projectId(),support.valid(new CreateBoardColumnRequest(i.name(),i.category(),i.afterColumnId())));
        return applied(support.project(c,"Board"));
    }
}
