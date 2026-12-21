package team.sprintory_backend.ai.agent.proposals.management;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.agent.proposals.DescribedItem;
import team.sprintory_backend.ai.agent.proposals.ProposalAction;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccessResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A mixed batch delegates to the same typed handlers as single-area tools. It has no write logic
 * of its own. Only complete, non-destructive, non-compound items can be combined, and every item
 * is checked for its real permission at both preview and Apply.
 */
@Component
@RequiredArgsConstructor
public class ManagementBatchAction implements ProposalAction<ManagementBatchAction.Item>, AiTool<ManagementBatchAction.Input> {
    // These are simple operations, not the destructive actions, lifecycle transitions, or compounds
    // whose internal task/card lists could bypass the overall 20-item limit.
    private static final Set<String> ALLOWED = Set.of(
            "REORDER_BACKLOG", "EDIT_SPRINT", "MOVE_SPRINT_TASKS", "START_SPRINT",
            "CREATE_MILESTONE", "EDIT_MILESTONE", "LINK_MILESTONE_TASKS", "RESTORE_MILESTONE",
            "ADD_DEPENDENCY", "REMOVE_DEPENDENCY", "LOG_TIME", "EDIT_TIME",
            "CREATE_ALLOCATION", "EDIT_ALLOCATION", "ADD_RETRO_CARDS", "CREATE_RETRO_ACTIONS", "CLOSE_RETRO",
            "ADD_BOARD_COLUMN", "EDIT_BOARD_COLUMN", "REORDER_BOARD_COLUMNS", "ADD_PROJECT_MEMBERS",
            "SET_PROJECT_ROLES", "RESTORE_TASK");

    public record Input(@NotEmpty @Size(max = 20) List<@NotNull @Valid Item> items) { }
    public record Item(
            @ToolParam(description = "Action type of an available non-destructive management tool, e.g. LINK_MILESTONE_TASKS")
            @NotBlank String actionType,
            @ToolParam(description = "One item using the exact fields of that tool's item schema")
            @NotEmpty Map<String, Object> parameters) { }

    private final ObjectProvider<ManagementAction<?, ?>> actions;
    private final ObjectMapper mapper;
    private final ManagementSupport support;

    @Override public String type() { return "MANAGEMENT_BATCH"; }
    @Override public String name() { return "management_batch"; }
    @Override public String label() { return "Prepared a combined management plan"; }
    @Override public String description() {
        return "Combine different simple non-destructive management actions in one atomic card (up to 20). "
                + "Use only action types corresponding to your other available tools and one item from each tool's schema. "
                + "Never put destructive actions, compound sprint/retro planning, close-sprint or lifecycle actions in this batch. "
                + "Use the dedicated tool for several ordered backlog moves. Nothing is applied automatically.";
    }
    @Override public ToolKind kind() { return ToolKind.WRITE; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<Input> inputType() { return Input.class; }
    @Override public Class<Item> itemType() { return Item.class; }
    @Override public boolean allItemsRequired() { return true; }
    @Override public boolean available(ProjectAccessResult access) {
        return AiTool.super.available(access) && access.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE
                && actions.orderedStream().anyMatch(a -> ALLOWED.contains(a.type()) && a.available(access));
    }
    @Override public String summary(List<DescribedItem> items) { return "Apply " + items.size() + " management changes"; }
    @Override public ToolResult execute(AiToolContext context, Input input) {
        support.valid(input);
        if (!available(context.access())) throw new org.springframework.security.access.AccessDeniedException("No management actions available.");
        return ToolResult.proposal(support.proposals().create(context, this, input.items()));
    }
    @Override public List<Item> prepare(AiToolContext context, List<Item> items) {
        List<Item> result = new ArrayList<>();
        long reorderCount = items.stream().filter(item -> "REORDER_BACKLOG".equalsIgnoreCase(item.actionType())).count();
        if (reorderCount > 1) throw new BadRequestException("Use reorder_backlog for multiple ordered backlog moves.");
        for (Item item : items) result.add(normalize(context, item, handler(item)));
        return result;
    }
    private <I> Item normalize(AiToolContext context, Item item, ManagementAction<I, ?> action) {
        support.authorize(context, action);
        I typed = read(item, action);
        support.valid(typed);
        List<I> prepared = action.prepare(context, List.of(typed));
        if (prepared.size() != 1) throw new BadRequestException("Choose a single simple action per mixed item.");
        Map<String, Object> parameters = mapper.readValue(mapper.writeValueAsString(prepared.get(0)),
                new tools.jackson.core.type.TypeReference<Map<String,Object>>() { });
        return new Item(action.type(), parameters);
    }
    @Override public DescribedItem describe(AiToolContext context, Item item) {
        return describeTyped(context, item, handler(item));
    }
    private <I> DescribedItem describeTyped(AiToolContext context, Item item, ManagementAction<I, ?> action) {
        DescribedItem described = action.describe(context, read(item, action));
        if (described.confirmationText() != null || !described.preview().inputs().isEmpty()) {
            throw new BadRequestException("This action needs its own proposal.");
        }
        var expected = described.expected();
        if (expected.subject() == null) return described;
        return new DescribedItem(described.preview(), new DescribedItem.Expected(action.type()+" / "+expected.subject(),
                expected.values()), described.source(), null);
    }
    @Override public Applied apply(AiToolContext context, Item item, Set<ConfirmationType> confirmed) {
        return applyTyped(context, item, handler(item), confirmed);
    }
    private <I> Applied applyTyped(AiToolContext context, Item item, ManagementAction<I, ?> action,
                                   Set<ConfirmationType> confirmed) {
        return action.apply(context, read(item, action), confirmed);
    }
    private ManagementAction<?, ?> handler(Item item) {
        if (item.actionType() == null) throw new BadRequestException("An action type is required.");
        String type = item.actionType().strip().toUpperCase(Locale.ROOT);
        if (!ALLOWED.contains(type)) throw new BadRequestException("This action must be proposed separately.");
        return actions.orderedStream().filter(action -> type.equals(action.type())).findFirst()
                .orElseThrow(() -> new BadRequestException("Unknown management action."));
    }
    private <I> I read(Item item, ManagementAction<I, ?> action) {
        try {
            return mapper.readerFor(action.itemType()).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(mapper.writeValueAsString(item.parameters()));
        } catch (JacksonException e) {
            throw new BadRequestException("The item does not match the " + action.type() + " schema.");
        }
    }
}
