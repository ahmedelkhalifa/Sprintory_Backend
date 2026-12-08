package team.sprintory_backend.report.repositories;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.report.dto.ReportTask;
import team.sprintory_backend.report.dto.SprintTaskRow;
import team.sprintory_backend.task.models.Task;

import java.util.Collection;
import java.util.List;

/**
 * The Sprint report's task reads (docs/reports-docs.md §5). The frozen data comes from the sprint
 * repositories (commitments, scope changes, outcomes); these give the live state.
 */
public interface SprintReportRepository extends Repository<Task, Long> {

    /** An active sprint's live top-level tasks now, in sprint order. */
    @Query("""
            select new team.sprintory_backend.report.dto.SprintTaskRow(t.id, t.estimate, t.status.category)
            from Task t where t.sprint.id = :sprintId and t.parent is null
            order by t.sprintPosition, t.id""")
    List<SprintTaskRow> liveTasks(@Param("sprintId") Long sprintId);

    /**
     * The listed tasks as they are now, deleted ones included: an ended sprint's lists keep
     * deleted tasks, shown by key and title. Native because {@code @SQLRestriction} would hide them.
     */
    @Query(value = """
            select t.id, t.task_key, t.title, t.estimate, t.assignee_id,
                   trim(u.first_name || ' ' || u.last_name), t.deleted_at is not null
            from tasks t left join users u on u.id = t.assignee_id
            where t.id in (:ids)""", nativeQuery = true)
    List<Object[]> taskRows(@Param("ids") Collection<Long> ids);

    /** {@link #taskRows} as {@link ReportTask}s; one query for every listed task. */
    default List<ReportTask> taskSummaries(Collection<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return taskRows(ids).stream().map(row -> new ReportTask(((Number) row[0]).longValue(), (String) row[1],
                (String) row[2], row[3] == null ? null : ((Number) row[3]).intValue(),
                row[4] == null ? null : ((Number) row[4]).longValue(), (String) row[5], (Boolean) row[6])).toList();
    }
}
