package team.sprintory_backend.ai.models;

import team.sprintory_backend.project.models.ProjectPermission;
import java.util.Map;
import java.util.Objects;

/** Advisory only; execution is not part of this feature. */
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
