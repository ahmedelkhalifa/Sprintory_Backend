package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.dto.ProjectBoardColumnResponse;
import team.sprintory_backend.project.dto.ReorderBoardColumnsRequest;
import team.sprintory_backend.project.services.ProjectBoardService;
import java.util.*;
import static team.sprintory_backend.ai.agent.proposals.management.ManagementSupport.*;

@Component
@RequiredArgsConstructor
public class ReorderColumnsAction implements ManagementAction<ReorderColumnsAction.Item, ReorderColumnsAction.Input> {
    public record Input(@NotEmpty @Size(max=20) List<@NotNull @Valid Item> items) implements Batch<Item> { }
    public record Item(@NotEmpty @Size(max=20) List<@NotNull @Positive Long> columnIds) { }
    private final ManagementSupport support;
    private final ProjectBoardService board;
    @Override public ManagementSupport support() { return support; }
    @Override public String type() { return "REORDER_BOARD_COLUMNS"; }
    @Override public String name() { return "reorder_board_columns"; }
    @Override public String description() { return "Reorder the complete active board column list from left to right. Prepare a proposal; nothing changes until Apply."; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.CONFIGURE_BOARD; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public Class<Input> inputType() { return Input.class; }

    @Override public List<Item> prepare(AiToolContext c, List<Item> items) { single(items);
    return items; }

    @Override public DescribedItem preview(AiToolContext c, Item i) {
        var old=support.columns(c);
        return described("Board columns","Board columns",facts("order",
                old.stream().map(ProjectBoardColumnResponse::id).toList()),support.project(c,"Board"),null,change("order",
                old.stream().map(ProjectBoardColumnResponse::name).toList(),i.columnIds().stream().map(id->support.column(c,
                id).name()).toList()));
    }
    @Override public Applied perform(AiToolContext c, Item i, Set<ConfirmationType> confirmed) {
        board.reorder(c.user(),c.projectId(),support.valid(new ReorderBoardColumnsRequest(i.columnIds())));
        return applied(support.project(c,"Board"));
    }
}
