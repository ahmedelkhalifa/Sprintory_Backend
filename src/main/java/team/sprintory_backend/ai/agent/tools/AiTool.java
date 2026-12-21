package team.sprintory_backend.ai.agent.tools;

import team.sprintory_backend.project.models.ProjectPermission;

/**
 * One assistant tool (docs/ai-docs.md §6). Register it as a bean; {@link AiToolRegistry} offers it to the
 * model only when the caller holds {@link #requiredPermission()}. {@link #execute} calls one existing
 * service as {@code context.user()}, never a repository, and binds every id to {@code context.projectId()}.
 *
 * @param <I> the input record; its JSON Schema is what the model sees
 */
public interface AiTool<I> {

    /** Stable and unique, snake_case. */
    String name();

    /** The step shown to the user, e.g. "Searched tasks". */
    String label();

    /** One or two sentences telling the model when to use it. Never contains data. */
    String description();

    ToolKind kind();

    ProjectPermission requiredPermission();

    Class<I> inputType();

    default boolean available(team.sprintory_backend.project.services.ProjectAccessResult access) {
        return access.can(requiredPermission()) && (kind() == ToolKind.READ
                || (access.project().getLifecycleStatus() == team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE
                    && !access.project().getWorkspace().isArchived()));
    }

    ToolResult execute(AiToolContext context, I input);
}
