package team.sprintory_backend.ai.engine;

import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.project.models.ProjectPermission;

import java.util.*;

final class RiskScoring {
    static final int WARNING = 40, CRITICAL = 70;
    static final int HISTORY_DAYS = 14, WIP_DAYS = 2, IN_PROGRESS_LIMIT = 3, HUB_LIMIT = 3;
    static final int MILESTONE_DAYS = 14, UNASSIGNED_SPRINT_DAYS = 5, WORKLOAD_DAYS = 14;
    static final int IMMINENT_DAYS = 2, NEAR_DAYS = 5, UNASSIGNED_DAYS = 7, FULL_WORKLOAD = 100;
    static final int COLUMN_MIN_TASKS = 3, COLUMN_RATIO = 2, COUNT_STEP = 10, RATIO_STEP = 20;
    static final int IMMINENT_TODO_SCORE = 90, NEAR_TASK_SCORE = 60, TIME_DECAY = 10;
    static final int OPEN_BLOCKER_SCORE = 70, LATER_BLOCKER_SCORE = 100, CARRY_PER_SPRINT = 50;
    static final int MAX_SCORE = 100;
    static final double TIME = .30, BLOCKED = .25, SUBTASKS = .10, OVERLOAD = .15,
            UNASSIGNED = .10, CARRY = .10;

    private RiskScoring() {}

    static int clamp(double n) { return (int) Math.round(Math.max(0, Math.min(100, n))); }
    static InsightFactor factor(String label, Object value, double weight, double normalized) {
        return new InsightFactor(label, value, weight, weight * normalized);
    }
    static int score(List<InsightFactor> factors) {
        return clamp(factors.stream().mapToDouble(InsightFactor::contribution).sum());
    }
    static Insight insight(InsightContext c, InsightType type, String version, String kind, InsightSubject subject,
                           String title, List<InsightFactor> factors, List<InsightSource> sources,
                           List<SuggestedAction> actions, Object facts) {
        int score = score(factors);
        if (score < WARNING) return null;
        // Only scalar fact values and source identities, not localized display labels, participate.
        var canonical = new StringBuilder(kind);
        for (var factor : factors) {
            Object value = factor.value();
            canonical.append('|').append(value.toString().length()).append(':').append(value)
                    .append(':').append(factor.weight()).append(':').append(factor.contribution());
        }
        sources.stream().map(s -> s.type() + ":" + s.id()).distinct().sorted()
                .forEach(s -> canonical.append('|').append(s));
        canonical.append('|').append(facts);
        return new Insight(InsightKeys.create(type, subject, c.projectId(), version, canonical.toString()),
                type, score >= CRITICAL ? InsightSeverity.CRITICAL : InsightSeverity.WARNING,
                score, title, subject, new InsightExplanation(factors, sources, version), actions);
    }
    static InsightSubject subject(RiskFacts.Work t) { return new InsightSubject(SubjectType.TASK, t.id(), t.label()); }
    static SuggestedAction action(String label, String type, ProjectPermission permission, String key, long id) {
        return new SuggestedAction(label, type, Map.of(key, id), permission);
    }
}
