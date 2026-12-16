package team.sprintory_backend.slack.dto;

import java.time.Instant;

public record SlackChannel(long id, String teamId, String teamName, String channelId,
    String channelName, Long connectedById, String connectedByName, Instant connectedAt,
    String configurationUrl, String status, boolean sprintEvents, boolean taskDone,
    boolean projectLifecycle, boolean taskCreatedAssigned, boolean includeSubtasks,
    boolean fileSync, String fileSyncStatus) {
    public SlackSwitches switches() {
        return new SlackSwitches(sprintEvents, taskDone, projectLifecycle, taskCreatedAssigned,
            includeSubtasks, fileSync);
    }
}
