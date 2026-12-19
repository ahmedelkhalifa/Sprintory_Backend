package team.sprintory_backend.ai.repositories;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
        Long getMilestoneId();
    }

    /** Live top-level tasks outside DONE columns, in no sprint or in one that has not ended. */
    @Query("""
            select t.id as id, t.key as taskKey, t.title as title, t.type as type, t.priority as priority,
                c.name as statusName, t.dueDate as dueDate, t.createdAt as createdAt,
                t.backlogRank as backlogRank, s.id as sprintId, t.milestone.id as milestoneId
            from Task t join t.status c left join t.sprint s
            where t.project.id = :projectId and t.parent is null
              and c.category <> team.sprintory_backend.project.models.BoardColumnCategory.DONE
              and (s.id is null or s.status in (team.sprintory_backend.sprint.models.SprintStatus.PLANNED,
                  team.sprintory_backend.sprint.models.SprintStatus.ACTIVE))""")
    List<OpenTask> findOpenTasks(@Param("projectId") Long projectId);
}
