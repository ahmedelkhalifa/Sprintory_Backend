package team.sprintory_backend.ai.models;

import team.sprintory_backend.ai.engine.InsightKeys;
import java.util.List;
import java.util.Objects;

public record Insight(String key, InsightType type, InsightSeverity severity, int score, String title,
                      InsightSubject subject, InsightExplanation explanation, List<SuggestedAction> suggestedActions) {
    public Insight {
        Objects.requireNonNull(type);
        Objects.requireNonNull(severity);
        Objects.requireNonNull(subject);
        Objects.requireNonNull(explanation);
        if (!InsightKeys.valid(key) || !key.startsWith(type + ":" + subject.type() + ":" + subject.id() + ":")
                || score < 0 || score > 100 || title == null || title.isBlank()) {
            throw new IllegalArgumentException("Invalid insight");
        }
        suggestedActions = List.copyOf(suggestedActions);
    }
}
