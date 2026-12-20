package team.sprintory_backend.ai.models;

import team.sprintory_backend.project.models.ProjectPermission;
import java.util.Map;
import java.util.Objects;

/** Advisory only. InsightProposals turns some types into a proposal the user can apply (docs/ai-docs.md §15.6). */
public record SuggestedAction(String label, String type, Map<String, Object> parameters,
                              ProjectPermission requiredPermission) {
    public SuggestedAction {
        if (label == null || label.isBlank() || type == null || type.isBlank()) {
            throw new IllegalArgumentException("Invalid suggestion");
        }
        parameters = Map.copyOf(parameters);
        Objects.requireNonNull(requiredPermission);
    }
}
