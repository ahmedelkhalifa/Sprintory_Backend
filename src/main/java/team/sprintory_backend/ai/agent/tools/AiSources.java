package team.sprintory_backend.ai.agent.tools;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.engine.InsightContext;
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
        return task(fill(taskPath, context), taskId, label);
    }

    public InsightSource sprint(AiToolContext context, long sprintId, String label) {
        return sprint(fill(sprintPath, context), sprintId, label);
    }

    public InsightSource milestone(AiToolContext context, long milestoneId, String label) {
        return milestone(fill(milestonePath, context), milestoneId, label);
    }

    /** A project-wide view (PROJECT, WORKLOAD, REPORT, COLUMN): its id is the project's. */
    public InsightSource project(AiToolContext context, SourceType type, String label) {
        return new InsightSource(type, context.projectId(), label, fill(projectPath, context));
    }

    // The same links for the insight rules, which have no chat behind them.

    public InsightSource task(InsightContext context, long taskId, String label) {
        return task(fill(taskPath, context.workspaceId(), context.projectId()), taskId, label);
    }

    public InsightSource sprint(InsightContext context, long sprintId, String label) {
        return sprint(fill(sprintPath, context.workspaceId(), context.projectId()), sprintId, label);
    }

    public InsightSource milestone(InsightContext context, long milestoneId, String label) {
        return milestone(fill(milestonePath, context.workspaceId(), context.projectId()), milestoneId, label);
    }

    private static InsightSource task(String path, long taskId, String label) {
        return new InsightSource(SourceType.TASK, taskId, label, path.replace("{taskId}", String.valueOf(taskId)));
    }

    private static InsightSource sprint(String path, long sprintId, String label) {
        return new InsightSource(SourceType.SPRINT, sprintId, label,
                path.replace("{sprintId}", String.valueOf(sprintId)));
    }

    private static InsightSource milestone(String path, long milestoneId, String label) {
        return new InsightSource(SourceType.MILESTONE, milestoneId, label,
                path.replace("{milestoneId}", String.valueOf(milestoneId)));
    }

    private static String fill(String path, AiToolContext context) {
        return fill(path, context.access().project().getWorkspace().getId(), context.projectId());
    }

    private static String fill(String path, long workspaceId, long projectId) {
        return path.replace("{workspaceId}", String.valueOf(workspaceId))
                .replace("{projectId}", String.valueOf(projectId));
    }
}
