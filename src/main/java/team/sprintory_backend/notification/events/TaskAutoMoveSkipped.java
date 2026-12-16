package team.sprintory_backend.notification.events;

import java.util.List;
import team.sprintory_backend.task.models.Task;

/**
 * A merged pull request did not move a task to Done, because a manual move would need a
 * confirmation nobody can give: the keys of its open blockers, and how many of its subtasks are
 * not Done (R28, docs/integrations-docs.md §4.5). There is no actor.
 */
public record TaskAutoMoveSkipped(Task task, int prNumber, List<String> blockerKeys, long openSubtasks) {}
