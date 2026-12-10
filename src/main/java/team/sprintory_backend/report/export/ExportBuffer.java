package team.sprintory_backend.report.export;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;

/** Cap bytes before exposing any response, including the final ZIP central directory. */
final class ExportBuffer extends OutputStream {
    static final int MAX_BYTES = 20 * 1024 * 1024;
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final int limit;
    ExportBuffer() { this(MAX_BYTES); }
    ExportBuffer(int limit) { this.limit = limit; }
    private void check(int length) {
        if (Thread.currentThread().isInterrupted()) throw ExportException.timedOut();
        if (length > limit - bytes.size()) throw ExportException.tooLarge();
    }
    @Override public void write(int value) { check(1); bytes.write(value); }
    @Override public void write(byte[] source, int offset, int length) {
        check(length); bytes.write(source, offset, length);
    }
    byte[] toByteArray() { return bytes.toByteArray(); }
}
