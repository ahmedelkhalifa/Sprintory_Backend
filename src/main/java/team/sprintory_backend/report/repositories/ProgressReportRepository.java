package team.sprintory_backend.report.repositories;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.report.dto.DayCount;
import team.sprintory_backend.report.dto.ProgressGroupRow;
import team.sprintory_backend.task.models.Task;

import java.time.LocalDate;
import java.util.List;

/**
 * The Progress report's reads (docs/reports-docs.md §4): aggregates only, never one row per task.
 * Every query counts the same tasks: live top-level tasks of the project, narrowed by the optional
 * sprint and milestone (null = no filter). JPQL gets {@code Task}'s {@code @SQLRestriction};
 * the one native query writes {@code deleted_at is null} itself.
 */
public interface ProgressReportRepository extends Repository<Task, Long> {

    /** Distinct live top-level tasks with recorded work changes, not raw history text. */
    @Query(value = """
            select count(distinct t.id) from tasks t join task_history h on h.task_id=t.id
            where t.project_id=:projectId and t.parent_task_id is null and t.deleted_at is null
              and h.occurred_at>=:fromAt and h.occurred_at<:toAt
              and h.type in ('FIELD_CHANGED','SPRINT_SCOPE_CHANGED','CARRIED_OVER',
                             'DEPENDENCY_ADDED','DEPENDENCY_REMOVED','RESTORED')
            """, nativeQuery = true)
    long changedTasks(@Param("projectId") Long projectId, @Param("fromAt") java.time.Instant fromAt,
                      @Param("toAt") java.time.Instant toAt);

    @Query("""
            select new team.sprintory_backend.report.dto.ProgressGroupRow(
                t.type, t.priority, a.id, concat(a.firstName, ' ', a.lastName), c.category,
                count(t), coalesce(sum(t.estimate), 0),
                coalesce(sum(case when t.estimate is null then 1 else 0 end), 0))
            from Task t join t.status c left join t.assignees a
            where t.project.id = :projectId and t.parent is null
              and (:sprintId is null or t.sprint.id = :sprintId)
              and (:milestoneId is null or t.milestone.id = :milestoneId)
            group by t.type, t.priority, a.id, a.firstName, a.lastName, c.category""")
    List<ProgressGroupRow> groups(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                                  @Param("milestoneId") Long milestoneId);

    @Query("""
            select new team.sprintory_backend.report.dto.ProgressGroupRow(
                t.type, t.priority, cast(null as Long), cast(null as String), c.category,
                count(t), coalesce(sum(t.estimate), 0),
                coalesce(sum(case when t.estimate is null then 1 else 0 end), 0))
            from Task t join t.status c
            where t.project.id = :projectId and t.parent is null
              and (:sprintId is null or t.sprint.id = :sprintId)
              and (:milestoneId is null or t.milestone.id = :milestoneId)
            group by t.type, t.priority, c.category""")
    List<ProgressGroupRow> totalsGroups(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                                  @Param("milestoneId") Long milestoneId);

    /** Due before {@code today} and not done: the rule of the task list's {@code overdueOnly}. */
    @Query("""
            select count(t) from Task t
            where t.project.id = :projectId and t.parent is null
              and (:sprintId is null or t.sprint.id = :sprintId)
              and (:milestoneId is null or t.milestone.id = :milestoneId)
              and t.dueDate < :today and t.status.category <> :done""")
    long overdueCount(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                      @Param("milestoneId") Long milestoneId, @Param("today") LocalDate today,
                      @Param("done") BoardColumnCategory done);

    /** At least one live blocker that is not done: the rule of the task list's {@code blockedOnly}. */
    @Query("""
            select count(t) from Task t
            where t.project.id = :projectId and t.parent is null
              and (:sprintId is null or t.sprint.id = :sprintId)
              and (:milestoneId is null or t.milestone.id = :milestoneId)
              and exists (select 1 from TaskDependency d, Task b
                          where d.blockedId = t.id and d.projectId = :projectId
                            and b.id = d.blockerId and b.status.category <> :done)""")
    long blockedCount(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                      @Param("milestoneId") Long milestoneId, @Param("done") BoardColumnCategory done);

    /** Tasks created on each day of [{@code from}, {@code to}] (server dates); days without any are left out. */
    @Query("""
            select new team.sprintory_backend.report.dto.DayCount(cast(t.createdAt as LocalDate), count(t))
            from Task t
            where t.project.id = :projectId and t.parent is null
              and (:sprintId is null or t.sprint.id = :sprintId)
              and (:milestoneId is null or t.milestone.id = :milestoneId)
              and cast(t.createdAt as LocalDate) between :from and :to
            group by cast(t.createdAt as LocalDate)
            order by cast(t.createdAt as LocalDate)""")
    List<DayCount> createdPerDay(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                                 @Param("milestoneId") Long milestoneId,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Tasks now in a {@code DONE} column, by completion day: the last column move in the task
     * history, or the creation time when the task never moved. A task completed, reopened and
     * completed again therefore counts once, on its last completion. Column names are not used.
     * Native because it combines the history's {@code Instant} with the task's local creation time.
     */
    @Query(value = """
            select day, count(*) from (
                select cast(coalesce((select max(h.occurred_at) from task_history h
                                      where h.task_id = t.id and h.field = 'STATUS'),
                                     t.created_at) as date) as day
                from tasks t join project_board_columns c on c.id = t.status_column_id
                where t.project_id = :projectId and t.parent_task_id is null and t.deleted_at is null
                  and c.category = 'DONE'
                  and (cast(:sprintId as bigint) is null or t.sprint_id = :sprintId)
                  and (cast(:milestoneId as bigint) is null or t.milestone_id = :milestoneId)
            ) done
            where day between :from and :to
            group by day order by day""", nativeQuery = true)
    List<Object[]> completedRows(@Param("projectId") Long projectId, @Param("sprintId") Long sprintId,
                                 @Param("milestoneId") Long milestoneId,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** {@link #completedRows} as {@link DayCount}s. */
    default List<DayCount> completedPerDay(Long projectId, Long sprintId, Long milestoneId,
                                           LocalDate from, LocalDate to) {
        return completedRows(projectId, sprintId, milestoneId, from, to).stream()
                .map(row -> new DayCount(row[0] instanceof java.sql.Date date ? date.toLocalDate() : (LocalDate) row[0],
                        ((Number) row[1]).longValue()))
                .toList();
    }
}
