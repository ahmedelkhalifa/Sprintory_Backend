package team.sprintory_backend.ai.agent.dto;

import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.proposals.ConfirmationType;
import team.sprintory_backend.ai.models.InsightSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A proposal as the card shows it (docs/ai-docs.md §7). The nested records are also the JSON stored in
 * {@code ai_proposals}, so renaming one of their fields breaks stored proposals.
 */
public record ProposalResponse(UUID id, Long projectId, ProposalStatus status, String actionType,
                               Map<String, Object> parameters, Preview preview, boolean destructive,
                               String confirmationText, List<Confirmation> confirmations,
                               List<InsightSource> sources, String failureReason, List<Result> results,
                               Instant createdAt, Instant expiresAt) {

    /** One {@link PreviewItem} per entry of {@code parameters.items}, in the same order. */
    public record Preview(String summary, List<PreviewItem> items) { }

    public record PreviewItem(String label, List<Change> changes) { }

    /** Plain text as a person reads it. {@code current} is null for an empty field and for something new. */
    public record Change(String field, String current, String proposed) {

        private static final int MAX_LENGTH = 500;

        public Change {
            current = cut(current);
            proposed = cut(proposed);
        }

        private static String cut(String value) {
            return value == null || value.length() <= MAX_LENGTH ? value : value.substring(0, MAX_LENGTH - 1) + "…";
        }
    }

    public record Confirmation(ConfirmationType type, String message) { }

    /** {@code item} is the position in the preview; {@code warning} is a soft one, like a WIP limit. */
    public record Result(Integer item, InsightSource source, String warning) { }
}
