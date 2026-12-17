package team.sprintory_backend.slack.models;

/** Retry delay for both Slack delivery queues (in seconds). */
public final class SlackRetryPolicy {
    private SlackRetryPolicy() {
    }

    public static long retryDelay(int attempts) {
        return switch (attempts) {
            case 1 -> 60;
            case 2 -> 300;
            case 3 -> 900;
            case 4 -> 3600;
            default -> 21600;
        };
    }
}
