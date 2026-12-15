package team.sprintory_backend.project.handover;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Component;
import team.sprintory_backend.attachment.models.AttachmentType;
import team.sprintory_backend.project.dto.ProjectClosureSummary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/** Explicit export projections. No credentials, storage keys or deleted comment bodies in the ZIP. */
@Component
@RequiredArgsConstructor
class HandoverSnapshotLoader {
    static final long MAX_ATTACHMENT_BYTES = 512L * 1024 * 1024;
    private static final long MAX_METADATA_CHARS = 16L * 1024 * 1024;
    private static final int MAX_ROWS = 100_000;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    private static final String TASKS = """
            select jsonb_build_object('id',t.id,'key',t.task_key,'title',t.title,'type',t.type,
                'priority',t.priority,'statusId',t.status_column_id,'statusName',c.name,'statusCategory',c.category,
                'closedAsWontDo',t.closed_as_wont_do,'assigneeId',a.first_id,
                'assigneeName',a.first_name,'assigneeIds',coalesce(a.ids,'[]'::jsonb),
                'assignees',coalesce(a.people,'[]'::jsonb),
                'estimate',t.estimate,'estimateMinutes',t.estimate_minutes,'description',t.description,
                'parentTaskId',t.parent_task_id,'sprintId',coalesce(t.sprint_id,p.sprint_id),
                'milestoneId',coalesce(t.milestone_id,p.milestone_id),'startDate',t.start_date,'dueDate',t.due_date,
                'createdAt',t.created_at,'updatedAt',t.updated_at,'carriedOverCount',t.carry_over_count,
                'labels',coalesce((select jsonb_agg(l.label order by l.label) from task_labels l where l.task_id=t.id),'[]'::jsonb))::text
            from tasks t join project_board_columns c on c.id=t.status_column_id
                left join lateral (
                    select min(u.id) as first_id,
                        (array_agg(concat(u.first_name,' ',u.last_name) order by u.id))[1] as first_name,
                        jsonb_agg(u.id order by u.id) as ids,
                        jsonb_agg(jsonb_build_object('id',u.id,'name',concat(u.first_name,' ',u.last_name)) order by u.id) as people
                    from task_assignees ta join users u on u.id=ta.user_id where ta.task_id=t.id
                ) a on true left join tasks p on p.id=t.parent_task_id
            where t.project_id=? and t.deleted_at is null order by t.task_number,t.id
            """;
    private static final String COMMENTS = """
            select jsonb_build_object('id',c.id,'taskId',c.task_id,'taskKey',t.task_key,'authorId',c.author_id,
                'authorName',case when u.id is not null then concat(u.first_name,' ',u.last_name) end,
                'body',case when c.deleted_at is null then c.body end,'createdAt',c.created_at,
                'editedAt',c.edited_at,'deletedAt',c.deleted_at,'deletedById',c.deleted_by_id)::text
            from task_comments c join tasks t on t.id=c.task_id left join users u on u.id=c.author_id
            where t.project_id=? and t.deleted_at is null order by c.task_id,c.created_at,c.id
            """;
    private static final String HISTORY = """
            select jsonb_build_object('id',h.id,'taskId',h.task_id,'taskKey',t.task_key,'type',h.type,'field',h.field,
                'oldValue',h.old_value,'newValue',h.new_value,'refId',h.ref_id,'actorId',h.actor_id,
                'actorName',h.actor_name,'occurredAt',h.occurred_at)::text
            from task_history h join tasks t on t.id=h.task_id
            where t.project_id=? and t.deleted_at is null order by h.task_id,h.occurred_at,h.id
            """;

    HandoverSnapshot load(ProjectClosureSummary.Saved closure) {
        Long projectId = closure.summary().projectId();
        Budget budget = new Budget();
        budget.add(json.writeValueAsString(closure).length());
        List<JsonNode> tasks = rows(TASKS, projectId, budget);
        List<JsonNode> comments = rows(COMMENTS, projectId, budget);
        List<JsonNode> history = rows(HISTORY, projectId, budget);
        List<HandoverSnapshot.Attachment> attachments = new ArrayList<>();
        long[] bytes = {0};
        query("""
                select a.id,a.task_id,t.task_key,a.file_name,a.file_type,a.size_bytes,a.storage_key
                from task_attachments a join tasks t on t.id=a.task_id
                where t.project_id=? and t.deleted_at is null and a.deleted_at is null order by a.task_id,a.id
                """, projectId, rs -> {
            long size = rs.getLong("size_bytes"), id = rs.getLong("id"), taskId = rs.getLong("task_id");
            if (size <= 0 || size > MAX_ATTACHMENT_BYTES - bytes[0]) throw tooLarge();
            bytes[0] += size;
            String name = rs.getString("file_name"), type = rs.getString("file_type");
            budget.add(name.length() + 200);
            attachments.add(new HandoverSnapshot.Attachment(id, taskId, rs.getString("task_key"), name, type,
                    size, rs.getString("storage_key"), path(taskId,id,name,AttachmentType.valueOf(type))));
        });
        return new HandoverSnapshot(closure, tasks, comments, history, List.copyOf(attachments));
    }

    private List<JsonNode> rows(String sql, Long projectId, Budget budget) {
        List<JsonNode> result = new ArrayList<>();
        query(sql, projectId, rs -> {
            String row = rs.getString(1);
            budget.add(row.length());
            result.add(json.readTree(row));
        });
        return List.copyOf(result);
    }

    private void query(String sql, Long projectId, RowCallbackHandler callback) {
        jdbc.query(con -> {
            var statement = con.prepareStatement(sql);
            statement.setLong(1, projectId);
            statement.setFetchSize(100);
            return statement;
        }, callback);
    }

    static String path(long taskId,long id,String name,AttachmentType type) {
        int dot = name.lastIndexOf('.');
        String stem = (dot > 0 ? name.substring(0,dot) : name).replaceAll("[^A-Za-z0-9._-]", "_");
        if (stem.length() > 80) stem = stem.substring(0,80);
        return "attachments/"+taskId+"/"+id+"-"+stem+"."+type.extensions().get(0);
    }

    private static IllegalArgumentException tooLarge() {
        return new IllegalArgumentException("Handover exceeds the export size limit.");
    }
    private static final class Budget {
        private long chars;
        private int rows;
        void add(long count) {
            chars += count;
            if (chars > MAX_METADATA_CHARS || ++rows > MAX_ROWS) throw tooLarge();
        }
    }
}
