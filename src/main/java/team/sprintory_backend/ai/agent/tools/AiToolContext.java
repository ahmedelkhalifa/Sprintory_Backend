package team.sprintory_backend.ai.agent.tools;

import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.user.models.User;

/**
 * Who is asking and in which project, built by the server for each answer. It reaches tools through
 * Spring AI's ToolContext, which is never sent to the model, so the model cannot change either.
 */
public record AiToolContext(User user, ProjectAccessResult access, AgentRun run) {

    public Long projectId() {
        return access.project().getId();
    }
}
