package team.sprintory_backend.ai.chat.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.ai.agent.dto.AgentAnswer.StopReason;
import team.sprintory_backend.ai.agent.dto.AgentMessage.Role;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.chat.dto.ChatDtos.ConversationResponse;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Repository
@RequiredArgsConstructor
public class ConversationStore {
    public static final Duration RETENTION = Duration.ofDays(30);
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public record Conversation(UUID id, long projectId, String title, boolean renamed, Instant createdAt,
                               Instant lastMessageAt, long nextSequence, UUID reservation, Instant reservedUntil) {
        public ConversationResponse response() {
            return new ConversationResponse(id, projectId, title, createdAt, lastMessageAt,
                    (lastMessageAt == null ? createdAt : lastMessageAt).plus(RETENTION));
        }
    }

    public record SavedMessage(UUID id, UUID conversationId, Role role, String text, List<InsightSource> sources,
                               List<AgentRun.Step> steps, List<UUID> proposalIds, Set<String> visibility,
                               StopReason stopReason, Instant createdAt) {}

    private static final String OWNED = "project_id=? and user_id=? and coalesce(last_message_at,created_at)>?";
    private static final RowMapper<Conversation> CONVERSATION = (r, n) -> new Conversation(
            r.getObject("id", UUID.class), r.getLong("project_id"), r.getString("title"), r.getBoolean("renamed"),
            instant(r,"created_at"), instant(r,"last_message_at"), r.getLong("next_sequence"),
            r.getObject("reservation",UUID.class), instant(r,"reserved_until"));

    public Conversation create(long project, long user, Instant now) {
        UUID id = UUID.randomUUID();
        db.update("insert into ai_conversations(id,project_id,user_id,title,created_at) values (?,?,?,?,?)",
                id, project, user, "New conversation", time(now));
        return require(project,user,id,now,false);
    }

    public List<Conversation> list(long project, long user, Instant now, int limit, long offset) {
        return db.query("select * from ai_conversations where " + OWNED
                        + " order by coalesce(last_message_at,created_at) desc,id limit ? offset ?",
                CONVERSATION, project,user,time(now.minus(RETENTION)),limit,offset);
    }

    public long count(long project, long user, Instant now) {
        return db.queryForObject("select count(*) from ai_conversations where " + OWNED,
                Long.class,project,user,time(now.minus(RETENTION)));
    }

    public Conversation require(long project,long user,UUID id,Instant now,boolean lock) {
        return db.query("select * from ai_conversations where id=? and " + OWNED + (lock ? " for update" : ""),
                CONVERSATION,id,project,user,time(now.minus(RETENTION))).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
    }

    public void rename(UUID id,String title) {
        db.update("update ai_conversations set title=?,renamed=true where id=?",title,id);
    }

    public void delete(UUID id) {
        db.update("delete from ai_conversations where id=?",id);
    }

    public void reserve(UUID id,UUID token,Instant until) {
        db.update("update ai_conversations set reservation=?,reserved_until=? where id=?",token,time(until),id);
    }

    public void release(UUID id,UUID token) {
        db.update("update ai_conversations set reservation=null,reserved_until=null where id=? and reservation=?",id,token);
    }

    public void finish(UUID id,String title,Instant at,long next) {
        db.update("""
                update ai_conversations set title=?,last_message_at=?,next_sequence=?,
                reservation=null,reserved_until=null where id=?
                """,title,time(at),next,id);
    }

    public void insert(SavedMessage m,long sequence) {
        db.update("""
                insert into ai_messages(id,conversation_id,sequence,role,text,sources,steps,proposal_ids,
                visibility,stop_reason,created_at) values (?,?,?,?,?,?,?,?,?,?,?)
                """,m.id(),m.conversationId(),sequence,m.role().name(),m.text(),json.writeValueAsString(m.sources()),
                json.writeValueAsString(m.steps()),json.writeValueAsString(m.proposalIds()),
                json.writeValueAsString(m.visibility()),m.stopReason()==null?null:m.stopReason().name(),time(m.createdAt()));
    }

    public List<SavedMessage> messages(UUID id,int limit,long offset) {
        return db.query("select * from ai_messages where conversation_id=? order by sequence desc limit ? offset ?",
                this::message,id,limit,offset);
    }

    public long messageCount(UUID id) {
        return db.queryForObject("select count(*) from ai_messages where conversation_id=?",Long.class,id);
    }

    public int purge(Instant now) {
        return db.update("delete from ai_conversations where coalesce(last_message_at,created_at)<=?",time(now.minus(RETENTION)));
    }

    private SavedMessage message(ResultSet r,int n) throws SQLException {
        String stop = r.getString("stop_reason");
        return new SavedMessage(r.getObject("id",UUID.class),r.getObject("conversation_id",UUID.class),
                Role.valueOf(r.getString("role")),r.getString("text"),
                json.readValue(r.getString("sources"),new TypeReference<List<InsightSource>>() {}),
                json.readValue(r.getString("steps"),new TypeReference<List<AgentRun.Step>>() {}),
                json.readValue(r.getString("proposal_ids"),new TypeReference<List<UUID>>() {}),
                json.readValue(r.getString("visibility"),new TypeReference<Set<String>>() {}),
                stop==null?null:StopReason.valueOf(stop),instant(r,"created_at"));
    }

    public static Instant instant(ResultSet r,String name) throws SQLException {
        OffsetDateTime value = r.getObject(name,OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
    public static OffsetDateTime time(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
