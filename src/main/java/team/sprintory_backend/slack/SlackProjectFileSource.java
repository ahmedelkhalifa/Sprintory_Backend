package team.sprintory_backend.slack;

import java.io.IOException;
import java.io.InputStream;

/** Internal integration boundary, not an API. Implement against the real project-wide file service.
 * Both operations must scope lookup to (projectId, fileId), enforce current source eligibility,
 * and return absent for removed files. No task attachments or caller-supplied paths.
 * The returned stream must have bounded storage read timeouts and must not hold a DB transaction
 * open during transfer. The delivery worker owns closing the stream and its private spool.
 */
public interface SlackProjectFileSource {
    Source open(long projectId, long fileId) throws IOException;
    boolean exists(long projectId, long fileId) throws IOException;

    record Source(String name, long length, InputStream bytes) implements AutoCloseable {
        @Override public void close() throws IOException { bytes.close(); }
        @Override public String toString() { return "Project file source (redacted)"; }
    }
}
