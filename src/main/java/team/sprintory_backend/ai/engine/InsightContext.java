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
                             List<TaskFacts> openTasks) {
    public InsightContext { openTasks = List.copyOf(openTasks); }
}
