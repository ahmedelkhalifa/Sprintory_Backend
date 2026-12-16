package team.sprintory_backend.slack.dto;

import java.util.List;

public record SlackSettings(boolean configured, boolean canManage, List<SlackChannel> channels) {
}
