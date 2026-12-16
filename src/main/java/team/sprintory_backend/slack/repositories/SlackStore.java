package team.sprintory_backend.slack.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.slack.dto.SlackChannel;
import team.sprintory_backend.slack.dto.SlackSwitches;
import team.sprintory_backend.slack.exceptions.SlackException;
import team.sprintory_backend.slack.models.SlackConnection;
import team.sprintory_backend.slack.models.SlackEventKind;
import team.sprintory_backend.slack.models.SlackJob;
import team.sprintory_backend.slack.models.SlackRetryPolicy;
import team.sprintory_backend.slack.services.SlackClient;

import java.util.List;
import java.util.UUID;

/** SQL operations are called inside service transactions. No HTTP is done here. */
@Repository
@RequiredArgsConstructor
public class SlackStore {
    private final JdbcTemplate db;
    private static final RowMapper<SlackConnection> CONNECTION = (r, i) -> new SlackConnection(r.getLong("project_id"),
        r.getLong("generation"), new SlackChannel(r.getLong("id"), r.getString("team_id"), r.getString("team_name"),
        r.getString("channel_id"), r.getString("channel_name"), r.getObject("connected_by", Long.class), r.getString("connected_by_name"),
        r.getTimestamp("connected_at").toInstant(), r.getString("configuration_url"), r.getString("status"), r.getBoolean("sprint_events"),
        r.getBoolean("task_done"), r.getBoolean("project_lifecycle"), r.getBoolean("task_created_assigned"), r.getBoolean("include_subtasks"),
        r.getBoolean("file_sync"), r.getString("file_sync_status")), r.getString("webhook_url_encrypted"));
    private static final RowMapper<SlackJob> JOB = (r, i) -> new SlackJob(r.getLong("id"), r.getLong("connection_id"),
        r.getLong("generation"), SlackEventKind.valueOf(r.getString("event_kind")), r.getBoolean("subtask"), r.getString("message"),
        r.getInt("attempts"), r.getString("status"));
    public List<SlackConnection> connections(long projectId) {
        return db.query("select * from slack_connection where project_id=? and disconnected_at is null order by id",
            CONNECTION, projectId);
    }

    public SlackConnection connection(long id) {
        return first(db.query("select * from slack_connection where id=? and disconnected_at is null", CONNECTION,
            id));
    }

    public SlackConnection lockConnection(long project, long id) {
        return first(db.query("select * from slack_connection where id=? and project_id=? and disconnected_at is null for update",
            CONNECTION, id, project));
    }

    public SlackConnection lockConnection(long id) {
        return first(db.query("select * from slack_connection where id=? and disconnected_at is null for update",
            CONNECTION, id));
    }

    private static <T> T first(List<T> list) {
        return list.isEmpty() ?  null:list.get(0);
    }

    public void state(String hash, long project, long user) {
        db.update("insert into slack_oauth_state(state_hash,project_id,user_id,expires_at) values(?,?,?,now()+interval '10 minutes')",
            hash, project, user);
    }

    public boolean consume(String hash, long project, long user) {
        return db.update("delete from slack_oauth_state where state_hash=? and project_id=? and user_id=? and expires_at>now()",
            hash, project, user) == 1;
    }

    public SlackChannel connect(long project, long user, String name, SlackClient.Installation i, String encrypted,
        String encryptedBot) {
        String fileStatus = encryptedBot == null ? "REAUTH_REQUIRED":"READY";
        SlackConnection old = connections(project).stream()
                .filter(c -> c.channel().teamId().equals(i.getTeamId())
                            && c.channel().channelId().equals(i.getChannelId()))
                .findFirst().orElse(null);
        if (old == null) {
            if (connections(project).size() >= 5) {
                throw SlackException.limit();
            }
            Long id = db.queryForObject("""
                    insert into slack_connection(project_id, team_id, team_name, channel_id, channel_name,
                        webhook_url_encrypted, configuration_url, connected_by, connected_by_name, connected_at,
                        bot_token_encrypted, file_sync_status)
                    values(?, ?, ?, ?, ?, ?, ?, ?, ?, now(), ?, ?) returning id
                    """, Long.class, project, i.getTeamId(), i.getTeamName(), i.getChannelId(),
                        i.getChannelName(), encrypted, i.getConfiguration(), user, name, encryptedBot, fileStatus);
            return connection(id).channel();
        }
        // Serialize with delivery completion before invalidating old work.
        lockConnection(old.channel().id());
        db.update("""
                update slack_connection set team_name=?, channel_name=?, webhook_url_encrypted=?,
                    configuration_url=?, connected_by=?, connected_by_name=?, connected_at=now(),
                    status='CONNECTED', generation=generation+1, bot_token_encrypted=?, file_sync_status=?
                where id=?
                """, i.getTeamName(), i.getChannelName(), encrypted, i.getConfiguration(), user, name,
                    encryptedBot, fileStatus, old.channel().id());
        // Preserve unsent messages and switches on a healthy refresh, but fence a request
        // that was already claimed with the old secret. Broken connections have no pending jobs.
        db.update("update slack_outbox set generation=generation+1 where connection_id=? and status='PENDING'",
            old.channel().id());
        db.update("update slack_outbox set " +
                    "status='CANCELLED',last_error='refreshed',claim_token=null,lease_until=null where " +
                    "connection_id=? and status='SENDING'",
            old.channel().id());
        return connection(old.channel().id()).channel();
    }

    public void disconnect(long id) {
        db.update("""
                update slack_connection set webhook_url_encrypted=null, bot_token_encrypted=null,
                    file_sync_status='REAUTH_REQUIRED', status='DISCONNECTED', disconnected_at=now(),
                    generation=generation+1 where id=?
                """, id);
        cancel(id, "disconnected");
    }

    public void switches(long id, SlackSwitches s) {
        db.update("update slack_connection set " +
                    "sprint_events=?,task_done=?,project_lifecycle=?,task_created_assigned=?,include_subtasks=?,file_sync=? where id=?",
            s.sprintEvents(), s.taskDone(), s.projectLifecycle(), s.taskCreatedAssigned(), s.includeSubtasks(), s.fileSync(),
            id);
        db.update("""
            update slack_outbox set status='CANCELLED',last_error='switch_disabled',claim_token=null,lease_until=null
            where connection_id=? and status in ('PENDING','SENDING') and
              ((event_kind='SPRINT' and not ?) or (event_kind='TASK_DONE' and not ?) or
               (event_kind='LIFECYCLE' and not ?) or (event_kind='TASK_CREATED_ASSIGNED' and not ?) or (subtask and not ?))
            """, id, s.sprintEvents(), s.taskDone(), s.projectLifecycle(), s.taskCreatedAssigned(), s.includeSubtasks());
    }

    public void cancel(long id, String reason) {
        db.update("update slack_outbox set status='CANCELLED',last_error=?,claim_token=null,lease_until=null " +
                    "where connection_id=? and status in ('PENDING','SENDING')",
            reason, id);
    }

    public void cancelOrdinary(long project) {
        db.update("""
        update slack_outbox set status='CANCELLED',last_error='project_closed',claim_token=null,lease_until=null
        where connection_id in (select id from slack_connection where project_id=?) and event_kind<>'LIFECYCLE' and status in ('PENDING','SENDING')
        """, project);
    }

    public void enqueue(long project, SlackEventKind kind, boolean subtask, String payload, String dedup) {
        // One statement for all eligible channels. The project write transaction is the outbox transaction.
        db.update("""
            insert into slack_outbox(connection_id,generation,event_kind,subtask,message,dedup_key)
            select id,generation,?,?,?,? from slack_connection
            where project_id=? and status='CONNECTED' and (not ? or include_subtasks) and
              case ? when 'SPRINT' then sprint_events when 'TASK_DONE' then task_done
                     when 'LIFECYCLE' then project_lifecycle else task_created_assigned end
            on conflict (connection_id,dedup_key) do nothing
            """, kind.name(), subtask, payload, dedup, project, subtask, kind.name());
    }

    public List<Long> due() {
        return db.queryForList("""
        select o.id from slack_outbox o join slack_connection c on c.id=o.connection_id
        left join slack_channel_rate r on r.team_id=c.team_id and r.channel_id=c.channel_id
        where c.status='CONNECTED' and o.status='PENDING' and o.next_attempt_at<=now()
          and (r.next_at is null or r.next_at<=now()) and (r.lease_until is null or r.lease_until<=now())
        order by o.next_attempt_at,o.id limit 100
        """, Long.class);
    }

    public SlackJob job(long id) {
        return first(db.query("select * from slack_outbox where id=?", JOB, id));
    }

    public SlackJob lockJob(long id) {
        return first(db.query("select * from slack_outbox where id=? and status='PENDING' and next_attempt_at<=now() for update",
            JOB, id));
    }

    public String lockProject(long project) {
        return first(db.queryForList("select lifecycle_status from projects where id=? for update", String.class,
            project));
    }

    public boolean reserve(SlackConnection c, UUID token) {
        db.update("insert into slack_channel_rate(team_id,channel_id,next_at) values(?,?,now()) on conflict do nothing",
            c.channel().teamId(), c.channel().channelId());
        return db.update("""
            update slack_channel_rate set lease_token=?,lease_until=now()+interval '60 seconds',next_at=now()+interval '1 second'
            where team_id=? and channel_id=? and next_at<=now() and (lease_until is null or lease_until<=now())
            """, token, c.channel().teamId(), c.channel().channelId()) == 1;
    }

    public void release(SlackConnection c, UUID token, long retryAfter) {
        // A provider rate limit is a channel-wide pause, even if the original connection was removed.
        db.update("""
            update slack_channel_rate set lease_token=null,lease_until=null,next_at=greatest(next_at,now()+make_interval(secs=>?))
            where team_id=? and channel_id=? and lease_token=?
            """, (double)Math.max(1, retryAfter), c.channel().teamId(), c.channel().channelId(), token);
    }

    public void claim(long id, UUID token) {
        db.update("update slack_outbox set status='SENDING',attempts=attempts+1,claim_token=?,lease_until=now()+interval '60 seconds' where id=?",
            token, id);
    }

    public boolean validClaim(long id, UUID token) {
        return Boolean.TRUE.equals(db.queryForObject("select exists(select 1 from slack_outbox where id=? and status='SENDING' and claim_token=? and lease_until>now())",
            Boolean.class, id, token));
    }

    public boolean validTest(SlackConnection c) {
        return Boolean.TRUE.equals(db.queryForObject("select exists(select 1 from slack_connection c join projects p on p.id=c.project_id join " +
                    "workspaces w on w.id=p.workspace_id where c.id=? and c.generation=? and c.status='CONNECTED' " +
                    "and p.lifecycle_status='ACTIVE' and w.archived_at is null)",
            Boolean.class, c.channel().id(), c.generation()));
    }

    public boolean validConnection(SlackConnection c) {
        return Boolean.TRUE.equals(db.queryForObject("select exists(select 1 from slack_connection where id=? and generation=? and status='CONNECTED')",
            Boolean.class, c.channel().id(), c.generation()));
    }

    public void cancelJob(long id) {
        db.update("update slack_outbox set " +
                    "status='CANCELLED',last_error='not_eligible',claim_token=null,lease_until=null where id=? and " +
                    "status in ('PENDING','SENDING')",
            id);
    }

    public void finish(long id, UUID token, SlackClient.Result result, int attempts) {
        String status;
        long delay = 0;
        switch (result.outcome()) {
            case SENT -> status = "SENT";
            case BROKEN, FAILED -> status = "FAILED";
            default -> {
                status = attempts >= 6 ? "FAILED":"PENDING";
                delay = Math.max(SlackRetryPolicy.retryDelay(attempts), result.retryAfter());
            }
        }
        db.update("""
            update slack_outbox set status=?,last_error=?,next_attempt_at=now()+make_interval(secs=>?),
                sent_at=case when ?='SENT' then now() else null end,claim_token=null,lease_until=null
            where id=? and status='SENDING' and claim_token=?
            """, status, result.error(), (double)delay, status, id, token);
    }

    public boolean broken(SlackConnection c) {
        int n = db.update("update slack_connection set " +
                    "status='NEEDS_RECONNECTING',webhook_url_encrypted=null,bot_token_encrypted=null,file_sync_status='REAUTH_REQUIRED',generation=generation+1 where id=? and generation=? and status='CONNECTED'",
            c.channel().id(), c.generation());
        if (n == 1) {
            cancel(c.channel().id(), "needs_reconnecting");
        }
        return n == 1;
    }

    public void cleanup() {
        db.update("delete from slack_oauth_state where expires_at<=now()");
        db.update("""
            update slack_outbox set status=case when attempts>=6 then 'FAILED' else 'PENDING' end,
              last_error='worker_lease_expired',next_attempt_at=now()+make_interval(secs=>case attempts when 1 then 60 when 2 then 300 when 3 then 900 when 4 then 3600 else 21600 end),claim_token=null,lease_until=null
            where status='SENDING' and lease_until<=now()
            """);
        db.update("delete from slack_outbox where status in ('SENT','FAILED','CANCELLED') and created_at<now()-interval '30 days'");
    }
}
