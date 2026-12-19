package team.sprintory_backend.ai.engine;

import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.sprint.dto.ActiveSprintStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * Immutable facts common to all rules. Later rule stories add typed calculator snapshots here.
 *
 * @param activeSprint null when the project has none
 * @param openTasks    the open top-level tasks (docs/ai-docs.md §12.1)
 */
public record InsightContext(long projectId, long workspaceId, String workspaceSlug,
                             ProjectTemplate template, LocalDate today, ActiveSprintStatus activeSprint,
                             List<TaskFacts> openTasks, RiskFacts risks) {
    public InsightContext { openTasks = List.copyOf(openTasks); }

    public InsightContext(long projectId, long workspaceId, String workspaceSlug, ProjectTemplate template,
                          LocalDate today, ActiveSprintStatus activeSprint, List<TaskFacts> openTasks) {
        this(projectId, workspaceId, workspaceSlug, template, today, activeSprint, openTasks, RiskFacts.EMPTY);
    }

    public InsightContext(long projectId, long workspaceId, String workspaceSlug, ProjectTemplate template,
                          LocalDate today, RiskFacts risks) {
        this(projectId, workspaceId, workspaceSlug, template, today, null, List.of(), risks);
    }

    public InsightContext withRisks(RiskFacts risks) {
        return new InsightContext(projectId, workspaceId, workspaceSlug, template, today, activeSprint, openTasks, risks);
    }
}
