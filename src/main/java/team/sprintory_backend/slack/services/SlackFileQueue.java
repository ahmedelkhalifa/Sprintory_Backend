package team.sprintory_backend.slack.services;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.slack.models.SlackConnection;
import team.sprintory_backend.slack.repositories.SlackStore;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SlackFileQueue {
    private final JdbcTemplate db;
    private final SlackClient client;
    private final SlackStore connections;
    record Job(long id, long connectionId, long generation, long sourceId, int attempts, String status) {
    }

    private static final RowMapper<Job> JOB = (r, i) -> new Job(r.getLong("id"), r.getLong("connection_id"), r.getLong("generation"),
        r.getLong("source_file_id"), r.getInt("attempts"), r.getString("status"));

    /** Called only for a newly stored project-file record, inside its original transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(long project, long source) {
        if (!client.configured() || source <= 0 || !"ACTIVE".equals(connections.lockProject(project))) {
            return;
        }
        if (!lockWritableWorkspace(project)) {
            return;
        }
        db.update("""
            insert into slack_file_outbox(connection_id,generation,source_file_id)
            select id,generation,? from slack_connection where project_id=? and status='CONNECTED'
              and file_sync and file_sync_status='READY'
            on conflict (connection_id,source_file_id) do nothing
            """, source, project);
    }
    /** Called in the source-delete transaction; the job remains for operational history. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sourceDeleted(long project, long source) {
        db.update("""
            update slack_file_outbox set status=case when status='COMPLETING' then 'UNCERTAIN' else 'CANCELLED' end,
              last_error='source_removed',finished_at=now(),claim_token=null,lease_until=null
            where source_file_id=? and connection_id in (select id from slack_connection where project_id=?)
              and status in ('PENDING','UPLOADING','COMPLETING')
            """, source, project);
    }

    boolean lockWritableWorkspace(long project) {
        // Serialize source enqueue/claim with workspace archive, without holding a lock across HTTP.
        return !db.queryForList("""
            select w.id from workspaces w join projects p on p.workspace_id=w.id
            where p.id=? and w.archived_at is null for share of w
            """, Long.class, project).isEmpty();
    }

    List<Long> due() {
        return db.queryForList("""
        select o.id from slack_file_outbox o join slack_connection c on c.id=o.connection_id
        left join slack_file_team_rate r on r.team_id=c.team_id
        where o.status='PENDING' and o.next_attempt_at<=now()
          and (r.next_at is null or r.next_at<=now()) and (r.lease_until is null or r.lease_until<=now())
        order by o.next_attempt_at,o.id limit 50
        """, Long.class);
    }
    Job job(long id) {
        return first(db.query("select * from slack_file_outbox where id=?", JOB, id));
    }
    Job lockDue(long id) {
        return first(db.query("select * from slack_file_outbox where id=? and status='PENDING' and next_attempt_at<=now() for update",
            JOB, id));
    }

    String encryptedBot(long id) {
        return first(db.queryForList("select bot_token_encrypted from slack_connection where id=?", String.class,
            id));
    }

    boolean reserve(String team, UUID token) {
        db.update("insert into slack_file_team_rate(team_id) values(?) on conflict do nothing", team);
        return db.update("""
            update slack_file_team_rate set lease_token=?,lease_until=now()+interval '5 minutes'
            where team_id=? and next_at<=now() and (lease_until is null or lease_until<=now())
            """, token, team) == 1;
    }

    void release(String team, UUID token, long pause) {
        db.update("""
            update slack_file_team_rate set lease_token=null,lease_until=null,next_at=greatest(next_at,now()+make_interval(secs=>?))
            where team_id=? and lease_token=?
            """, (double)Math.max(1, pause), team, token);
    }

    void claim(long id, UUID token) {
        db.update("""
        update slack_file_outbox set status='UPLOADING',attempts=attempts+1,slack_file_id=null,claim_token=?,lease_until=now()+interval '5 minutes'
        where id=?
        """, token, id);
    }

    boolean eligible(SlackConnection c, Job j) {
        return c != null && c.connected() && c.generation() == j.generation() && c.channel().fileSync() && "READY".equals(c.channel().fileSyncStatus());
    }

    void cancel(long id, String code) {
        db.update("""
        update slack_file_outbox set status=case when status='COMPLETING' then 'UNCERTAIN' else 'CANCELLED' end,
          last_error=?,finished_at=now(),claim_token=null,lease_until=null
        where id=? and status in ('PENDING','UPLOADING','COMPLETING')
        """, code, id);
    }
    /** Fenced progress update: never resurrect an expired or cancelled claim. */
    boolean checkpoint(long id, UUID token, SlackConnection c, String fileId, boolean complete) {
        int n = db.update("""
            update slack_file_outbox o set slack_file_id=coalesce(?,slack_file_id),status=?,lease_until=now()+interval '5 minutes'
            where o.id=? and o.status='UPLOADING' and o.claim_token=? and o.lease_until>now()
              and exists(select 1 from slack_connection c join projects p on p.id=c.project_id join workspaces w on w.id=p.workspace_id
                where c.id=o.connection_id and c.generation=o.generation and c.status='CONNECTED' and c.file_sync
                  and c.file_sync_status='READY' and p.lifecycle_status='ACTIVE' and w.archived_at is null)
            """, fileId, complete ? "COMPLETING":"UPLOADING", id, token);
        if (n != 1) {
            return false;
        }
        // The job and workspace-wide rate lease must both belong to us before an external call.
        return db.update("""
            update slack_file_team_rate set lease_until=now()+interval '5 minutes'
            where team_id=? and lease_token=? and lease_until>now()
            """, c.channel().teamId(), token) == 1;
    }

    boolean finish(long id, UUID token, String status, String code, long delay) {
        return db.update("""
        update slack_file_outbox set status=?,last_error=?,next_attempt_at=now()+make_interval(secs=>?),
          finished_at=case when ?='PENDING' then null else now() end,claim_token=null,lease_until=null
        where id=? and claim_token=? and status in ('UPLOADING','COMPLETING')
        """, status, code, (double)delay, status, id, token) == 1;
    }

    boolean suspend(SlackConnection c, String status) {
        return db.update("""
        update slack_connection set file_sync_status=?,bot_token_encrypted=null
        where id=? and generation=? and status='CONNECTED' and file_sync_status='READY'
        """, status, c.channel().id(), c.generation()) == 1;
    }

    void cleanup() {
        db.update("""
            update slack_file_outbox set status=case when status='COMPLETING' then 'UNCERTAIN' when attempts>=6 then 'FAILED' else 'PENDING' end,
              last_error='worker_lease_expired',next_attempt_at=now()+make_interval(secs=>case attempts when 1 then 60 when 2 then 300 when 3 then 900 when 4 then 3600 else 21600 end),
              finished_at=case when status='COMPLETING' or attempts>=6 then now() else null end,claim_token=null,lease_until=null
            where status in ('UPLOADING','COMPLETING') and lease_until<=now()
            """);
        db.update("delete from slack_file_outbox where status in ('SENT','FAILED','CANCELLED','UNCERTAIN') and finished_at<now()-interval '30 days'");
        db.update("delete from slack_file_team_rate where next_at<now()-interval '30 days' and (lease_until is null or lease_until<=now())");
    }

    private static <T> T first(List<T> rows) {
        return rows.isEmpty() ? null:rows.get(0);
    }
}
