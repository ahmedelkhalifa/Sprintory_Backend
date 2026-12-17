package team.sprintory_backend.notification.events;

import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;

/**
 * A task moved to another board column. The names are the columns as they were at the move.
 * {@code actorName} is the name shown for who moved it: the actor's name, or for a move by GitHub
 * "GitHub (PR #12) - &lt;assignee&gt;" (R28), when {@code actor} is the assignee or null.
 */
public record TaskStatusChanged(Task task, User actor, String actorName, String fromStatus, String toStatus,
                                team.sprintory_backend.project.models.BoardColumnCategory fromCategory,
                                team.sprintory_backend.project.models.BoardColumnCategory toCategory) {
    public TaskStatusChanged(Task task, User actor, String actorName, String fromStatus, String toStatus) {
        this(task, actor, actorName, fromStatus, toStatus, null, null);
    }
}
