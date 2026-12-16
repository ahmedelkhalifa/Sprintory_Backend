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
            select t.id, t.task_key, t.title, t.estimate, a.user_id,
                   trim(u.first_name || ' ' || u.last_name), t.deleted_at is not null
            from tasks t left join task_assignees a on a.task_id = t.id
            left join users u on u.id = a.user_id
            where t.id in (:ids) order by t.id, a.user_id""", nativeQuery = true)
    List<Object[]> taskRows(@Param("ids") Collection<Long> ids);

    /** {@link #taskRows} as {@link ReportTask}s; one query for every listed task. */
    default List<ReportTask> taskSummaries(Collection<Long> ids) {
        if (ids.isEmpty()) return List.of();
        var grouped = new java.util.LinkedHashMap<Long, java.util.List<Object[]>>();
        for (Object[] row : taskRows(ids))
            grouped.computeIfAbsent(((Number) row[0]).longValue(), ignored -> new java.util.ArrayList<>()).add(row);
        return grouped.values().stream().map(rows -> {
            Object[] first = rows.get(0);
            var assignees = rows.stream().filter(row -> row[4] != null)
                    .map(row -> new team.sprintory_backend.common.dto.UserRef(((Number) row[4]).longValue(), (String) row[5]))
                    .toList();
            return new ReportTask(((Number) first[0]).longValue(), (String) first[1], (String) first[2],
                    first[3] == null ? null : ((Number) first[3]).intValue(),
                    assignees.isEmpty() ? null : assignees.get(0).id(),
                    assignees.isEmpty() ? null : assignees.get(0).name(), (Boolean) first[6], assignees);
        }).toList();
    }
}
