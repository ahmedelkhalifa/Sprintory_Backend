package team.sprintory_backend.slack.exceptions;

import team.sprintory_backend.exceptionHandler.ErrorCode;

/** Safe, fixed messages only. Never wrap HTTP exceptions or provider payloads. */
public final class SlackException extends RuntimeException {
    private final int status;
    private final ErrorCode code;
    public SlackException(int status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public ErrorCode code() {
        return code;
    }

    public static SlackException unavailable() {
        return new SlackException(503, ErrorCode.SERVICE_UNAVAILABLE, "Slack is not configured.");
    }

    public static SlackException invalidState() {
        return new SlackException(400, ErrorCode.INVALID_TOKEN, "Slack authorization is invalid or expired. Connect again.");
    }

    public static SlackException authorization() {
        return new SlackException(400, ErrorCode.SLACK_AUTHORIZATION_FAILED, "Slack did not accept the authorization. Connect again.");
    }

    public static SlackException upstream() {
        return new SlackException(502, ErrorCode.SLACK_UNAVAILABLE, "Slack could not be reached. Try again later.");
    }

    public static SlackException broken() {
        return new SlackException(409, ErrorCode.SLACK_NEEDS_RECONNECTING, "Slack channel needs reconnecting.");
    }

    public static SlackException rate() {
        return new SlackException(429, ErrorCode.SLACK_RATE_LIMIT, "Slack channel is busy or rate limited. Try again later.");
    }

    public static SlackException limit() {
        return new SlackException(409, ErrorCode.SLACK_CHANNEL_LIMIT_REACHED, "A project can have at most 5 Slack channels.");
    }

    public static SlackException fileUnavailable() {
        return new SlackException(409, ErrorCode.SLACK_FILE_SYNC_UNAVAILABLE, "Reconnect this Slack channel before enabling file synchronization.");
    }

    public static SlackException delivery() {
        return new SlackException(502, ErrorCode.SLACK_DELIVERY_FAILED, "Slack rejected the test message.");
    }
}
