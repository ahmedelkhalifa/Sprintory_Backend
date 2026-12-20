package team.sprintory_backend.ai.agent.dto;

import team.sprintory_backend.ai.agent.proposals.ConfirmationType;

import java.util.List;
import java.util.Set;

/**
 * What the user ticked and typed on the card (docs/ai-docs.md §14.2).
 *
 * @param items            positions in the preview, from 0; null applies all of them
 * @param confirmationText what was typed for a destructive proposal
 */
public record ApplyProposalRequest(List<Integer> items, Set<ConfirmationType> confirmations,
                                   String confirmationText) {

    public ApplyProposalRequest {
        confirmations = confirmations == null ? Set.of() : confirmations;
    }
}
