package team.sprintory_backend.timelog.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.report.export.ExportException;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.timelog.dto.TimeReportFilter;
import team.sprintory_backend.timelog.dto.TimeReportResponse;
import team.sprintory_backend.timelog.dto.TimeReportResponse.*;

import java.time.LocalDate;
import java.util.Locale;

/** All statements use the same authorized project and filter predicate. No per-entry queries. */
@Repository
@RequiredArgsConstructor
public class TimeReportRepository {
    private final NamedParameterJdbcTemplate jdbc;

    private static final String AUTHOR = "coalesce(nullif(trim(u.first_name || ' ' || u.last_name), ''), 'Deleted user')";
    private static final String BASE = """
        from time_entry e
        join tasks t on t.id = e.task_id and t.project_id = e.project_id
        left join tasks p on p.id = t.parent_task_id and p.project_id = e.project_id
        left join users u on u.id = e.user_id
        where e.project_id = :projectId and e.deleted_at is null and t.deleted_at is null
        and (t.parent_task_id is null or (p.id is not null and p.deleted_at is null))
        """;

    public TimeReportResponse read(long projectId, Long parentOrTaskId, TimeReportFilter filter, boolean canViewAll) {
        return read(projectId, parentOrTaskId, filter, canViewAll, false, false);
    }

    public TimeReportResponse readExport(long projectId, TimeReportFilter filter, boolean canViewAll, boolean pdf) {
        return read(projectId, null, filter, canViewAll, true, pdf);
    }

    private TimeReportResponse read(long projectId, Long parentOrTaskId, TimeReportFilter filter,
                                    boolean canViewAll, boolean export, boolean pdf) {
        var params = new MapSqlParameterSource("projectId", projectId);
        var where = new StringBuilder(BASE);
        if (parentOrTaskId != null) {
            where.append(" and (t.id = :root or t.parent_task_id = :root)");
            params.addValue("root", parentOrTaskId);
        }
        if (filter.userId() != null) {
            where.append(" and e.user_id = :userId"); params.addValue("userId", filter.userId());
        }
        if (filter.taskId() != null) {
            where.append(" and t.id = :taskId"); params.addValue("taskId", filter.taskId());
        }
        if (filter.sprintId() != null) {
            where.append(" and (case when t.parent_task_id is null then t.sprint_id else p.sprint_id end) = :sprintId");
            params.addValue("sprintId", filter.sprintId());
        }
        if (filter.milestoneId() != null) {
            where.append(" and (case when t.parent_task_id is null then t.milestone_id else p.milestone_id end) = :milestoneId");
            params.addValue("milestoneId", filter.milestoneId());
        }
        if (filter.from() != null) {
            where.append(" and e.work_date >= :fromDate"); params.addValue("fromDate", filter.from());
        }
        if (filter.to() != null) {
            where.append(" and e.work_date <= :toDate"); params.addValue("toDate", filter.to());
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            where.append(" and (lower(t.task_key) like :pattern escape '\\' or lower(t.title) like :pattern escape '\\')");
            params.addValue("pattern", "%" + Pageables.escapeLike(filter.q().trim().toLowerCase(Locale.ROOT)) + "%");
        }
        String sql = where.toString();
        params.addValue("limit", filter.size()).addValue("offset", (long) filter.page() * filter.size());
        var counts = jdbc.queryForObject("select count(*), coalesce(sum(e.minutes), 0) " + sql, params,
                (rs, row) -> new long[]{rs.getLong(1), rs.getLong(2)});
        if (export) {
            // Bound input memory independently of compression. This is a conservative safety guard,
            // not paging: refuse, never silently truncate a CSV. PDF still includes all aggregates.
            if (!pdf) {
                Long textBytes = jdbc.queryForObject("select coalesce(sum(octet_length(t.title) + "
                        + "octet_length(coalesce(e.note, '')) + octet_length(" + AUTHOR + ") + 256), 0) "
                        + sql, params, Long.class);
                if (textBytes != null && textBytes > 100L * 1024 * 1024) throw ExportException.tooLarge();
            }
            params.addValue("offset", 0L).addValue("limit", pdf ? 1000 : counts[0]);
        }
        var content = jdbc.query("select e.id, t.id, t.task_key, t.title, e.user_id, " + AUTHOR
                + ", e.work_date, e.minutes, e.note " + sql + " order by e.work_date desc, e.id desc limit :limit offset :offset",
                params, (rs, row) -> new Entry(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        new UserRef(rs.getLong(5), rs.getString(6)), rs.getObject(7, LocalDate.class), rs.getInt(8), rs.getString(9)));
        var byUser = jdbc.query("select e.user_id, " + AUTHOR + ", sum(e.minutes) " + sql
                        + " group by e.user_id, " + AUTHOR + " order by 2, 1", params,
                (rs, row) -> new UserTotal(new UserRef(rs.getLong(1), rs.getString(2)), rs.getLong(3)));
        var byTask = jdbc.query("select t.id, t.task_key, t.title, sum(e.minutes) " + sql
                        + " group by t.id, t.task_key, t.title order by t.task_key, t.id", params,
                (rs, row) -> new TaskTotal(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)));
        var byDay = jdbc.query("select e.work_date, sum(e.minutes) " + sql
                        + " group by e.work_date order by e.work_date desc", params,
                (rs, row) -> new DayTotal(rs.getObject(1, LocalDate.class), rs.getLong(2)));
        long count = counts[0];
        int pages = (int) Math.min(Integer.MAX_VALUE, count / filter.size() + (count % filter.size() == 0 ? 0 : 1));
        return new TimeReportResponse(new PageResponse<>(content, filter.page(), filter.size(), count, pages),
                counts[1], byUser, byTask, byDay, filter.from(), filter.to(), canViewAll);
    }
}
