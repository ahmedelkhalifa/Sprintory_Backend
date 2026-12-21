package team.sprintory_backend.chat.repositories;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import lombok.RequiredArgsConstructor;
import team.sprintory_backend.chat.dto.ChatChannelResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ChatReadRepository {
    private final JdbcTemplate jdbc;

    public List<ChatChannelResponse> channels(Long projectId, Long userId, boolean canPost) {
        return jdbc.query("""
            SELECT c.id, c.project_id, c.name, c.is_default, c.archived_at, c.created_at,
                   r.last_read_message_id, count(m.id) AS unread_count
            FROM project_chat_channels c
            LEFT JOIN project_chat_read_states r ON r.channel_id = c.id AND r.user_id = ?
            LEFT JOIN project_chat_messages m ON m.channel_id = c.id AND c.archived_at IS NULL
                AND m.deleted_at IS NULL AND m.author_id IS DISTINCT FROM ?
                AND m.id > coalesce(r.last_read_message_id, 0)
            WHERE c.project_id = ?
            GROUP BY c.id, r.last_read_message_id
            ORDER BY (c.archived_at IS NOT NULL), c.is_default DESC, lower(c.name), c.id
            """, (rs, row) -> {
                Instant archived = instant(rs.getTimestamp("archived_at"));
                return new ChatChannelResponse(rs.getLong("id"), rs.getLong("project_id"),
                        rs.getString("name"), rs.getBoolean("is_default"), archived,
                        instant(rs.getTimestamp("created_at")), canPost && archived == null,
                        rs.getObject("last_read_message_id", Long.class), rs.getLong("unread_count"));
            }, userId, userId, projectId);
    }

    public List<ChatChannelResponse.ProjectUnread> workspaceUnread(Long workspaceId, Long userId) {
        return jdbc.query("""
            SELECT p.id, count(m.id) AS unread_count
            FROM projects p
            JOIN project_members pm ON pm.project_id = p.id AND pm.user_id = ?
            LEFT JOIN project_chat_channels c ON c.project_id = p.id AND c.archived_at IS NULL
            LEFT JOIN project_chat_read_states r ON r.channel_id = c.id AND r.user_id = pm.user_id
            LEFT JOIN project_chat_messages m ON m.channel_id = c.id AND m.deleted_at IS NULL
                AND m.author_id IS DISTINCT FROM pm.user_id AND m.id > coalesce(r.last_read_message_id, 0)
            WHERE p.workspace_id = ? GROUP BY p.id ORDER BY p.id
            """, (rs, row) -> new ChatChannelResponse.ProjectUnread(rs.getLong("id"), rs.getLong("unread_count")),
                userId, workspaceId);
    }

    /** Serialize with membership removal; it cannot leave a cursor behind for an ex-member. */
    public boolean lockMembership(Long projectId, Long userId) {
        return !jdbc.queryForList("""
                SELECT id FROM project_members WHERE project_id = ? AND user_id = ? FOR KEY SHARE
                """, Long.class, projectId, userId).isEmpty();
    }

    public void advance(Long projectId, Long channelId, Long userId, Long messageId) {
        jdbc.update("""
            INSERT INTO project_chat_read_states(project_id, channel_id, user_id, last_read_message_id)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (channel_id, user_id) DO UPDATE
                SET last_read_message_id = greatest(project_chat_read_states.last_read_message_id,
                        excluded.last_read_message_id), updated_at = now()
            WHERE project_chat_read_states.last_read_message_id IS NULL
                OR project_chat_read_states.last_read_message_id < excluded.last_read_message_id
            """, projectId, channelId, userId, messageId);
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
