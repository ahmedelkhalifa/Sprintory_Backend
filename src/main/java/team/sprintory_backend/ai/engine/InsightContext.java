package team.sprintory_backend.ai.engine;

import team.sprintory_backend.project.models.ProjectTemplate;
import java.time.LocalDate;

/** Immutable facts common to all rules. Later rule stories add typed calculator snapshots here. */
public record InsightContext(long projectId, long workspaceId, String workspaceSlug,
                             ProjectTemplate template, LocalDate today, RiskFacts risks) {
    public InsightContext(long projectId, long workspaceId, String workspaceSlug,
                          ProjectTemplate template, LocalDate today) {
        this(projectId, workspaceId, workspaceSlug, template, today, RiskFacts.EMPTY);
    }
}
