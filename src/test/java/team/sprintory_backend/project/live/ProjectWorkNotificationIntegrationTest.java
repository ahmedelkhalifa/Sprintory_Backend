package team.sprintory_backend.project.live;

import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;
import org.springframework.beans.factory.annotation.Autowired;
import team.sprintory_backend.AbstractIntegrationTest;

import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;

class ProjectWorkNotificationIntegrationTest extends AbstractIntegrationTest {
    @Autowired DataSource source;

    @Test void postgresDeliversOnlyCommittedSignalsAndCoalescesDuplicates() throws Exception {
        try (var listener = source.getConnection(); var writer = source.getConnection()) {
            listener.setAutoCommit(true);
            writer.setAutoCommit(false);
            try (var listen = listener.createStatement(); var write = writer.createStatement()) {
                listen.execute("listen sprintory_work_changed");
                PGConnection pg = listener.unwrap(PGConnection.class);
                write.execute("select pg_notify('sprintory_work_changed', '987654321')");
                writer.rollback();
                var rolledBack = pg.getNotifications(100);
                assertTrue(rolledBack == null || rolledBack.length == 0);
                write.execute("select pg_notify('sprintory_work_changed', '987654321')");
                write.execute("select pg_notify('sprintory_work_changed', '987654321')");
                writer.commit();
                var committed = pg.getNotifications(1000);
                assertNotNull(committed);
                assertEquals(1, committed.length);
                assertEquals("987654321", committed[0].getParameter());
                listen.execute("unlisten *");
            } finally { writer.rollback(); }
        }
    }
}
