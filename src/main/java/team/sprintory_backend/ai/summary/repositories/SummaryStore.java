package team.sprintory_backend.ai.summary.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

import static team.sprintory_backend.ai.chat.repositories.ConversationStore.instant;
import static team.sprintory_backend.ai.chat.repositories.ConversationStore.time;

@Repository
@RequiredArgsConstructor
public class SummaryStore {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private static final Duration COOLDOWN=Duration.ofMinutes(10);
    public record Saved(SummaryResponse response,Set<String> riskKeys) {}
    private record Reservation(Instant last,UUID token,Instant until) {}

    public Optional<Saved> latest(long project,Kind kind,Long sprintId) {
        String sql="select * from ai_saved_summaries where project_id=? and kind=? and sprint_id ";
        return (sprintId==null?db.query(sql+"is null",this::row,project,kind.name())
                :db.query(sql+"=?",this::row,project,kind.name(),sprintId)).stream().findFirst();
    }

    public void reserve(long project,long user,Kind kind,UUID token,Instant now,Duration lease) {
        db.update("""
                insert into ai_summary_generation(project_id,user_id,kind) values(?,?,?)
                on conflict do nothing
                """,project,user,kind.name());
        Reservation state=lock(project,user,kind);
        if(state.token()!=null && state.until().isAfter(now)) throw AiException.busy("A summary is already being generated.");
        if(state.last()!=null && state.last().plus(COOLDOWN).isAfter(now)) {
            long millis=Duration.between(now,state.last().plus(COOLDOWN)).toMillis();
            throw AiException.summaryCooldown((millis+999)/1000);
        }
        db.update("""
                update ai_summary_generation set reservation=?,reserved_until=?
                where project_id=? and user_id=? and kind=?
                """,token,time(now.plus(lease)),project,user,kind.name());
    }

    public void complete(long project,long user,Kind kind,UUID token,Instant now) {
        Reservation state=lock(project,user,kind);
        if(!token.equals(state.token()) || !state.until().isAfter(now))
            throw AiException.busy("The summary reservation expired. Try again.");
        db.update("""
                update ai_summary_generation set reservation=null,reserved_until=null,last_success_at=?
                where project_id=? and user_id=? and kind=?
                """,time(now),project,user,kind.name());
    }

    public void release(long project,long user,Kind kind,UUID token) {
        db.update("""
                update ai_summary_generation set reservation=null,reserved_until=null
                where project_id=? and user_id=? and kind=? and reservation=?
                """,project,user,kind.name(),token);
    }

    /** PostgreSQL's partial unique indexes serialize competing writers, preserving one latest per scope. */
    public void save(SummaryResponse s,Set<String> keys) {
        String conflict=s.sprintId()==null?"(project_id,kind) where sprint_id is null"
                :"(project_id,kind,sprint_id) where sprint_id is not null";
        db.update("""
                insert into ai_saved_summaries(id,project_id,kind,sprint_id,text,mode,key_numbers,sources,
                    generated_by,generated_by_name,generated_at,report_date,period_from,period_to,risk_comparison_at,risk_keys)
                values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) on conflict
                """+ " "+conflict+"""
                 do update set id=excluded.id,text=excluded.text,mode=excluded.mode,key_numbers=excluded.key_numbers,
                    sources=excluded.sources,generated_by=excluded.generated_by,generated_by_name=excluded.generated_by_name,
                    generated_at=excluded.generated_at,report_date=excluded.report_date,period_from=excluded.period_from,
                    period_to=excluded.period_to,risk_comparison_at=excluded.risk_comparison_at,risk_keys=excluded.risk_keys
                """,s.id(),s.projectId(),s.kind().name(),s.sprintId(),s.text(),s.mode().name(),
                json.writeValueAsString(s.keyNumbers()),json.writeValueAsString(s.sources()),s.generatedBy().id(),
                s.generatedBy().name(),time(s.generatedAt()),s.reportDate(),s.periodFrom(),s.periodTo(),
                time(s.riskComparisonAt()),json.writeValueAsString(keys));
    }

    private Reservation lock(long project,long user,Kind kind) {
        return db.query("""
                select * from ai_summary_generation where project_id=? and user_id=? and kind=? for update
                """,(r,n)->new Reservation(instant(r,"last_success_at"),r.getObject("reservation",UUID.class),
                instant(r,"reserved_until")),project,user,kind.name()).stream().findFirst()
                .orElseThrow(()->new team.sprintory_backend.exceptionHandler.ResourceNotFoundException("Project not found."));
    }

    private Saved row(ResultSet r,int n) throws SQLException {
        var s=new SummaryResponse(r.getObject("id",UUID.class),r.getLong("project_id"),Kind.valueOf(r.getString("kind")),
                r.getObject("sprint_id",Long.class),r.getString("text"),Mode.valueOf(r.getString("mode")),
                json.readValue(r.getString("key_numbers"),new TypeReference<List<KeyNumber>>() {}),
                json.readValue(r.getString("sources"),new TypeReference<List<InsightSource>>() {}),
                new Author(r.getLong("generated_by"),r.getString("generated_by_name")),instant(r,"generated_at"),
                r.getObject("report_date",LocalDate.class),r.getObject("period_from",LocalDate.class),
                r.getObject("period_to",LocalDate.class),instant(r,"risk_comparison_at"));
        return new Saved(s,json.readValue(r.getString("risk_keys"),new TypeReference<Set<String>>() {}));
    }
}
