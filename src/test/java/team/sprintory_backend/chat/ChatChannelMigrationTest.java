package team.sprintory_backend.chat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import team.sprintory_backend.AbstractIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Run the real V42 SQL against a small pre-V42 schema, not just against an empty database. */
class ChatChannelMigrationTest extends AbstractIntegrationTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void backfillsGeneralAndPreservesLegacyHistoryAndNotifications() throws Exception {
        String migration;
        try (var in = getClass().getResourceAsStream("/db/migration/V42__project_chat_channels.sql")) {
            assertNotNull(in);
            migration = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String schema = "chat_legacy_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement sql = connection.createStatement()) {
                sql.execute("create schema " + schema);
                try {
                    sql.execute("set search_path to " + schema);
                    sql.execute("""
                            create table projects(id bigint primary key);
                            create table project_members(id bigint primary key, project_id bigint references projects(id),
                                user_id bigint not null, unique(project_id,user_id));
                            create table project_chat_messages(id bigint primary key, project_id bigint references projects(id),
                                author_id bigint, author_name varchar(512), content_json text,
                                created_at timestamptz not null, edited_at timestamptz, deleted_at timestamptz);
                            create table notifications(id bigint primary key, read_at timestamptz);
                            insert into projects values (1),(2);
                            insert into project_members values (1,1,7),(2,2,7);
                            insert into project_chat_messages values
                                (10,1,7,'Old author','old payload','2026-11-06T12:00:00Z',null,null),
                                (12,1,7,'Old author',null,'2026-11-06T12:01:00Z',null,'2026-11-06T12:02:00Z');
                            insert into notifications values (1,null);
                            """);
                    sql.execute(migration);
                    assertEquals(2L, scalar(sql, "select count(*) from project_chat_channels where is_default"));
                    assertEquals(2L, scalar(sql, """
                        select count(*) from project_chat_messages m join project_chat_channels c
                          on m.channel_id = c.id and m.project_id = c.project_id
                        where c.is_default and m.id in (10,12)
                        """));
                    assertEquals(1L, scalar(sql, """
                        select count(*) from project_chat_messages
                        where id=10 and author_name='Old author' and content_json='old payload'
                          and created_at='2026-11-06T12:00:00Z'
                        """));
                    assertEquals(1L, scalar(sql, """
                        select count(*) from project_chat_messages where id=12 and deleted_at is not null
                        and content_json is null
                        """));
                    assertEquals(12L, scalar(sql, "select last_read_message_id from project_chat_read_states where project_id=1 and user_id=7"));
                    assertEquals(1L, scalar(sql, "select count(*) from notifications where chat_channel_id is null and read_at is null"));
                    sql.execute("insert into projects values(3)");
                    assertEquals(1L, scalar(sql, "select count(*) from project_chat_channels where project_id=3 and is_default"));
                } finally {
                    sql.execute("reset search_path");
                    sql.execute("drop schema " + schema + " cascade");
                }
            }
            return null;
        });
    }

    private static long scalar(Statement sql, String query) throws java.sql.SQLException {
        try (var result = sql.executeQuery(query)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }
}
