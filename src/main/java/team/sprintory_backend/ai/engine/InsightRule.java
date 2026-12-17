package team.sprintory_backend.ai.engine;

import team.sprintory_backend.ai.models.Insight;
import java.util.List;

/** Pure calculation: no repositories, clocks, HTTP or mutations. Register implementations as beans. */
public interface InsightRule {
    String version();
    default boolean requiresWorkload() { return false; }
    List<Insight> evaluate(InsightContext context);
}
