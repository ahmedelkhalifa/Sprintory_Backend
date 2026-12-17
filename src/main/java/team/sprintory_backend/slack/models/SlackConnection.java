package team.sprintory_backend.slack.models;

import team.sprintory_backend.slack.dto.SlackChannel;

/** Internal only. Never return this record in an HTTP response. */
public record SlackConnection(long projectId, long generation, SlackChannel channel, String encrypted) {
    @Override
    public String toString() {
        return "Slack connection " + channel.id();
    }

    public String identity() {
        return projectId + ":" + channel.teamId() + ":" + channel.channelId();
    }

    public boolean connected() {
        return "CONNECTED".equals(channel.status());
    }
}
