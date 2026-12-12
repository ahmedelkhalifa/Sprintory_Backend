package team.sprintory_backend.project.handover;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class HandoverJobRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<HandoverJob> ROW = (rs, i) -> new HandoverJob(
            rs.getObject("id", UUID.class), rs.getLong("project_id"), rs.getLong("closure_id"),
            rs.getObject("requested_by", Long.class), rs.getString("status"), instant(rs,"requested_at"),
            instant(rs,"started_at"), instant(rs,"ready_at"), instant(rs,"expires_at"),
            rs.getString("storage_key"), rs.getObject("size_bytes", Long.class), rs.getString("error"));

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    HandoverJob create(Long projectId, Long closureId, Long requester) {
        return jdbc.queryForObject("""
                insert into project_handover_jobs(id,project_id,closure_id,requested_by,status,requested_at)
                values (?,?,?,?,'QUEUED',now()) returning *
                """, ROW, UUID.randomUUID(), projectId, closureId, requester);
    }

    Optional<HandoverJob> find(Long projectId, UUID id) {
        return jdbc.query("select * from project_handover_jobs where project_id=? and id=?", ROW, projectId, id)
                .stream().findFirst();
    }

    List<HandoverJob> recent(Long projectId) {
        return jdbc.query("select * from project_handover_jobs where project_id=? order by requested_at desc,id desc limit 20",
                ROW, projectId);
    }

    Optional<HandoverJob> pending(Long projectId) {
        return jdbc.query("select * from project_handover_jobs where project_id=? and status in ('QUEUED','RUNNING')",
                ROW, projectId).stream().findFirst();
    }

    Optional<HandoverJob> reusable(Long projectId, Long closureId, Long requester) {
        return jdbc.query("""
                select * from project_handover_jobs where project_id=? and closure_id=? and requested_by=?
                and status='READY' and expires_at>now() order by ready_at desc limit 1
                """, ROW, projectId, closureId, requester).stream().findFirst();
    }

    /** One atomic statement, safe even if two processes poll at the same time. */
    Optional<HandoverJob> claim() {
        return jdbc.query("""
                update project_handover_jobs set status='RUNNING',started_at=now()
                where id=(select id from project_handover_jobs where status='QUEUED'
                    order by requested_at,id limit 1 for update skip locked)
                returning *
                """, ROW).stream().findFirst();
    }

    int ready(UUID id, String storageKey, long size) {
        return jdbc.update("""
                update project_handover_jobs set status='READY',storage_key=?,size_bytes=?,
                    ready_at=now(),expires_at=now()+interval '7 days',error=null
                where id=? and status='RUNNING'
                """, storageKey, size, id);
    }

    int fail(UUID id, String message) {
        return jdbc.update("update project_handover_jobs set status='FAILED',error=? where id=? and status='RUNNING'", message, id);
    }

    /** An interrupted process cannot leave a permanent RUNNING job. Never retry a partial package. */
    void expireAbandoned() {
        jdbc.update("""
                update project_handover_jobs set status='FAILED',error='Export was interrupted. Request a new export.'
                where status='RUNNING' and started_at < now()-interval '30 minutes'
                """);
    }

    /** Old completion packages must never become downloadable again after a reopen. */
    public void invalidateForReopen(Long projectId) {
        jdbc.update("""
                update project_handover_jobs set status='FAILED',storage_key=null,size_bytes=null,
                    error='Project was reopened. Complete it again before exporting.'
                where project_id=? and status in ('QUEUED','RUNNING','READY')
                """, projectId);
    }

    /** The attachment cleanup job removes unreferenced bytes. Keep recent metadata for troubleshooting. */
    void prune() {
        jdbc.update("""
                delete from project_handover_jobs where (status='FAILED' and requested_at<now()-interval '30 days')
                or (status='READY' and expires_at<now()-interval '30 days')
                """);
    }
}
