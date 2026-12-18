package team.sprintory_backend.ai.agent.tools;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.ai.models.SourceType;

/**
 * Source links for tool results (docs/ai-docs.md §6.3), from the same frontend paths as notifications and
 * calendar feeds. Pages without a route of their own (board, members, reports, workload) link to the project.
 */
@Component
public class AiSources {

    private final String taskPath;
    private final String projectPath;
    private final String sprintPath;
    private final String milestonePath;

    public AiSources(@Value("${app.notifications.task-path}") String taskPath,
                     @Value("${app.notifications.project-path}") String projectPath,
                     @Value("${app.integrations.calendar.sprint-path}") String sprintPath,
                     @Value("${app.integrations.calendar.milestone-path}") String milestonePath) {
        this.taskPath = taskPath;
        this.projectPath = projectPath;
        this.sprintPath = sprintPath;
        this.milestonePath = milestonePath;
    }

    public InsightSource task(AiToolContext context, long taskId, String label) {
        return new InsightSource(SourceType.TASK, taskId, label,
                fill(taskPath, context).replace("{taskId}", String.valueOf(taskId)));
    }

    public InsightSource sprint(AiToolContext context, long sprintId, String label) {
        return new InsightSource(SourceType.SPRINT, sprintId, label,
                fill(sprintPath, context).replace("{sprintId}", String.valueOf(sprintId)));
    }

    public InsightSource milestone(AiToolContext context, long milestoneId, String label) {
        return new InsightSource(SourceType.MILESTONE, milestoneId, label,
                fill(milestonePath, context).replace("{milestoneId}", String.valueOf(milestoneId)));
    }

    /** A project-wide view (PROJECT, WORKLOAD, REPORT, COLUMN): its id is the project's. */
    public InsightSource project(AiToolContext context, SourceType type, String label) {
        return new InsightSource(type, context.projectId(), label, fill(projectPath, context));
    }

    private static String fill(String path, AiToolContext context) {
        return path.replace("{workspaceId}", String.valueOf(context.access().project().getWorkspace().getId()))
                .replace("{projectId}", String.valueOf(context.projectId()));
    }
}
