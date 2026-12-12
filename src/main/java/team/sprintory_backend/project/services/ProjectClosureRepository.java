package team.sprintory_backend.project.services;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.project.dto.ProjectClosureSummary;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/** Append-only storage for project closure snapshots. Never update a stored summary. */
@Repository
@RequiredArgsConstructor
public class ProjectClosureRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public Long append(ProjectClosureSummary summary) {
        return jdbc.queryForObject("insert into project_closure_summaries(project_id, completed_at, body) values (?,?,?) returning id",
                Long.class, summary.projectId(), OffsetDateTime.ofInstant(summary.completedAt(), ZoneOffset.UTC),
                json.writeValueAsString(summary));
    }

    public Optional<ProjectClosureSummary.Saved> latest(Long projectId) {
        return jdbc.query("select id, body from project_closure_summaries where project_id=? order by id desc limit 1",
                (rs, row) -> new ProjectClosureSummary.Saved(rs.getLong("id"),
                        json.readValue(rs.getString("body"), ProjectClosureSummary.class)), projectId).stream().findFirst();
    }

    public Optional<ProjectClosureSummary.Saved> find(Long projectId, Long summaryId) {
        return jdbc.query("select id, body from project_closure_summaries where project_id=? and id=?",
                (rs, row) -> new ProjectClosureSummary.Saved(rs.getLong("id"),
                        json.readValue(rs.getString("body"), ProjectClosureSummary.class)), projectId, summaryId).stream().findFirst();
    }

    public List<Long> ids(Long projectId) {
        return jdbc.queryForList("select id from project_closure_summaries where project_id=? order by id desc", Long.class, projectId);
    }
}
