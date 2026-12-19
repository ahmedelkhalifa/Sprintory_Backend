package team.sprintory_backend.ai.engine;

import team.sprintory_backend.milestone.models.MilestoneStatus;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.List;

/**
 * One open task with what the rules need to know about it (docs/ai-docs.md §12.1).
 *
 * @param sprintId  null when the task is in no sprint (Scrum: the backlog)
 * @param milestone null when it is linked to none
 * @param blockers  its open blockers
 * @param blocks    the open tasks waiting for it, directly or through others, nearest first
 */
public record TaskFacts(long id, String key, String title, TaskType type, TaskPriority priority, String statusName,
                        LocalDate dueDate, LocalDate createdOn, long backlogRank, Long sprintId,
                        MilestoneFacts milestone, List<TaskRef> blockers, List<TaskRef> blocks) {

    public record MilestoneFacts(long id, String name, LocalDate targetDate, MilestoneStatus status) { }

    public record TaskRef(long id, String key, String title) { }

    public TaskFacts {
        blockers = List.copyOf(blockers);
        blocks = List.copyOf(blocks);
    }
}
