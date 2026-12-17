package team.sprintory_backend.ai.models;

import java.util.List;

public record InsightExplanation(List<InsightFactor> factors, List<InsightSource> sources, String ruleVersion) {
    public InsightExplanation {
        factors = List.copyOf(factors);
        sources = List.copyOf(sources.stream().distinct().toList());
        if (ruleVersion == null || ruleVersion.isBlank()) throw new IllegalArgumentException("Missing rule version");
    }
}
