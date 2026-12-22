package team.sprintory_backend.ai.repositories;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** The open tasks the assistant's rules look at, as plain columns in one query. */
public interface TaskFactsRepository extends Repository<Task, Long> {

    interface OpenTask {
        Long getId();
        String getTaskKey();
        String getTitle();
        TaskType getType();
        TaskPriority getPriority();
        String getStatusName();
        LocalDate getDueDate();
        LocalDateTime getCreatedAt();
        Long getBacklogRank();
        Long getSprintId();
        SprintStatus getSprintStatus();
        Long getMilestoneId();
    }

    /** Live top-level tasks outside DONE columns, whatever their sprint. */
    @Query("""
            select t.id as id, t.key as taskKey, t.title as title, t.type as type, t.priority as priority,
                c.name as statusName, t.dueDate as dueDate, t.createdAt as createdAt,
                t.backlogRank as backlogRank, s.id as sprintId, s.status as sprintStatus,
                t.milestone.id as milestoneId
            from Task t join t.status c left join t.sprint s
            where t.project.id = :projectId and t.parent is null
              and c.category <> team.sprintory_backend.project.models.BoardColumnCategory.DONE""")
    List<OpenTask> findOpenTasks(@Param("projectId") Long projectId);

    /** What the AI order reads besides the facts above (docs/ai-docs.md §12.12). */
    interface TaskDetails {
        Long getId();
        String getDescription();
        LocalDate getStartDate();
    }

    @Query("select t.id as id, t.description as description, t.startDate as startDate from Task t where t.id in :ids")
    List<TaskDetails> findDetails(@Param("ids") Collection<Long> ids);

    interface Assignee {
        Long getTaskId();
        String getFirstName();
        String getLastName();
    }

    @Query("""
            select t.id as taskId, u.firstName as firstName, u.lastName as lastName
            from Task t join t.assignees u where t.id in :ids order by u.firstName, u.lastName""")
    List<Assignee> findAssignees(@Param("ids") Collection<Long> ids);

    @Query("select t.id from Task t join t.assignees u where t.project.id = :projectId and u.id = :userId")
    Set<Long> findAssignedTo(@Param("projectId") Long projectId, @Param("userId") Long userId);
}
