package team.sprintory_backend.slack.models;

public record SlackJob(long id, long connectionId, long generation, SlackEventKind kind,
    boolean subtask, String message, int attempts, String status) {
}
