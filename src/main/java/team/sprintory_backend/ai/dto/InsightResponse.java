package team.sprintory_backend.ai.dto;

import team.sprintory_backend.ai.models.*;
import java.util.List;

public record InsightResponse(String key, InsightType type, InsightSeverity severity, int score, String title,
                              InsightSubject subject, InsightExplanation explanation,
                              List<SuggestedAction> suggestedActions, boolean dismissed) {
    public static InsightResponse of(Insight insight, List<SuggestedAction> actions, boolean dismissed) {
        return new InsightResponse(insight.key(), insight.type(), insight.severity(), insight.score(), insight.title(),
                insight.subject(), insight.explanation(), List.copyOf(actions), dismissed);
    }
}
