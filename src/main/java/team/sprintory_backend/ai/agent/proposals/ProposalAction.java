package team.sprintory_backend.ai.agent.proposals;

import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.models.InsightSource;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One kind of change a proposal can make (docs/ai-docs.md §15.8). Register it as a bean;
 * {@link ProposalService} does the rest. It only translates an item into calls of existing services as
 * {@code context.user()}: no repository writes and no rules of its own.
 *
 * @param <I> one item as stored in {@code parameters.items}
 */
public interface ProposalAction<I> {

    /** Unique and stable, because stored proposals name it, e.g. {@code UPDATE_TASKS}. */
    String type();

    Class<I> itemType();

    /** Management batches are applied as a whole; older task batches keep their selection UI. */
    default boolean allItemsRequired() { return false; }

    /** Only the explicitly registered reopen action may change a closed project. */
    default boolean permitsClosedProject() { return false; }

    /** Normalize or reject the submitted batch before creating a preview. */
    default List<I> prepare(AiToolContext context, List<I> items) { return items; }

    /** For drafts requiring card input, warnings known before the input is supplied. */
    default Set<ConfirmationType> draftConfirmations(AiToolContext context, I item) { return Set.of(); }

    /** Only fields explicitly declared on the stored preview may be filled here. */
    default I resolveInputs(I item, Map<String, String> inputs) { return item; }

    /** The card's title, e.g. "Create 3 tasks". */
    String summary(List<DescribedItem> items);

    /** Runs when the proposal is created and again on apply, before any item is applied. */
    DescribedItem describe(AiToolContext context, I item);

    /**
     * Makes the change, inside the transaction of {@link ProposalService}. Passes the confirmed warnings on to
     * the service; without them the service's own confirmation exception must come out unchanged.
     */
    Applied apply(AiToolContext context, I item, Set<ConfirmationType> confirmed);

    /** What was created or changed, and a soft warning such as a WIP limit, or null. */
    record Applied(InsightSource source, String warning) { }
}
