package team.sprintory_backend.calendar.exceptions;

import team.sprintory_backend.exceptionHandler.ErrorCode;

/**
 * The calendar feeds' 409 and 429 (docs/integrations-docs.md §5, "Error messages"). It carries
 * its own status and code, so one handler maps both.
 */
public class CalendarFeedException extends RuntimeException {

    private final int status;
    private final ErrorCode code;

    private CalendarFeedException(int status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public ErrorCode getCode() {
        return code;
    }

    /** The project is completed or archived. */
    public static CalendarFeedException readOnlyProject() {
        return new CalendarFeedException(409, ErrorCode.CONFLICT,
                "Calendar feeds cannot be created for a completed or archived project.");
    }

    public static CalendarFeedException rateLimited() {
        return new CalendarFeedException(429, ErrorCode.CALENDAR_FEED_RATE_LIMIT,
                "Too many requests for this calendar feed.");
    }
}
