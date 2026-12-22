package team.sprintory_backend.ai.agent.proposals.management;
import team.sprintory_backend.ai.agent.proposals.*;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectAccessResult;
import java.util.List;
import java.util.Set;

/** A typed tool and its handler share one schema; only the proposal service calls apply. */
public interface ManagementAction<I, T extends ManagementAction.Batch<I>> extends ProposalAction<I>, AiTool<T> {
    interface Batch<I> { List<I> items(); }
    ManagementSupport support();
    DescribedItem preview(AiToolContext context, I item);
    Applied perform(AiToolContext context, I item, Set<ConfirmationType> confirmed);
    default boolean scrumOnly() { return false; }
    @Override default boolean allItemsRequired() { return true; }
    @Override default ToolKind kind() { return ToolKind.WRITE; }
    @Override default String label() { return "Prepared " + name().replace('_', ' '); }
    @Override default String summary(List<DescribedItem> items) {
        String title = name().replace('_', ' ');
        title = Character.toUpperCase(title.charAt(0)) + title.substring(1);
        return items.size() == 1 ? title + ": " + items.get(0).preview().label()
                : title + " (" + items.size() + " items)";
    }
    @Override default boolean available(ProjectAccessResult access) {
        return AiTool.super.available(access) && (!scrumOnly()
                || access.project().getTemplate() == ProjectTemplate.SCRUM);
    }
    @Override default ToolResult execute(AiToolContext context, T input) {
        support().authorize(context, this);
        support().valid(input);
        return ToolResult.proposal(support().proposals().create(context, this, input.items()));
    }
    @Override default DescribedItem describe(AiToolContext context, I item) {
        support().authorize(context, this);
        support().valid(item);
        return preview(context, item);
    }
    @Override default Applied apply(AiToolContext context, I item, Set<ConfirmationType> confirmed) {
        support().authorize(context, this);
        support().valid(item);
        return perform(context, item, confirmed);
    }
}
