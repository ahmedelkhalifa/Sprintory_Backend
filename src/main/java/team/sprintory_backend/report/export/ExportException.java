package team.sprintory_backend.report.export;

/** A refusal before a file response is committed. */
public final class ExportException extends RuntimeException {
    private final int status;
    private ExportException(int status, String message) { super(message); this.status = status; }
    public int status() { return status; }
    public static ExportException tooLarge() {
        return new ExportException(413, "This export is too large. Narrow the date range or filters and try again.");
    }
    public static ExportException tooMany() {
        return new ExportException(429, "Too many exports, try again in a minute.");
    }
}
