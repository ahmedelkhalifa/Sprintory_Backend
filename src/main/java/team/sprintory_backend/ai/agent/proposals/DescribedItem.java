package team.sprintory_backend.ai.agent.proposals;

import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.models.InsightSource;

import java.util.Map;

/**
 * What one item of a proposal will change, read from the live data.
 *
 * @param source           the changed thing; null for something new
 * @param confirmationText what the user must type for a destructive item; null for any other
 */
public record DescribedItem(ProposalResponse.PreviewItem preview, Expected expected, InsightSource source,
                            String confirmationText) {

    /**
     * The current values of exactly the fields the item changes, with ids instead of names. Stored as JSON
     * and compared on apply, so they are text: a number could come back from JSON as another type.
     *
     * @param subject the short name in "MOB-42 changed since this proposal."
     * @param values  empty when the item only adds something to the subject (a subtask, a comment): then the
     *                subject must still exist, but its other edits do not matter
     */
    public record Expected(String subject, Map<String, String> values) {

        /** Something new: there is nothing to compare. */
        public static final Expected NOTHING = new Expected(null, Map.of());
    }
}
