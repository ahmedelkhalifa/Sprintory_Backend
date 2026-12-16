package team.sprintory_backend.slack.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** Read-only view for channel settings. Credentials are deliberately not mapped here. */
@Entity
@Immutable
@Table(name = "slack_connection")
public class SlackChannelRow {
    @Id
    private Long id;
    @Column(name = "project_id")
    private Long projectId;
    @Column(name = "team_id", length = 100)
    private String teamId;
    @Column(name = "team_name", length = 255)
    private String teamName;
    @Column(name = "channel_id", length = 100)
    private String channelId;
    @Column(name = "channel_name", length = 255)
    private String channelName;
    @Column(name = "connected_by")
    private Long connectedById;
    @Column(name = "connected_by_name", length = 255)
    private String connectedByName;
    @Column(name = "connected_at")
    private Instant connectedAt;
    @Column(name = "configuration_url", length = 1000)
    private String configurationUrl;
    @Column(name = "status", length = 24)
    private String status;
    @Column(name = "sprint_events")
    private boolean sprintEvents;
    @Column(name = "task_done")
    private boolean taskDone;
    @Column(name = "project_lifecycle")
    private boolean projectLifecycle;
    @Column(name = "task_created_assigned")
    private boolean taskCreatedAssigned;
    @Column(name = "include_subtasks")
    private boolean includeSubtasks;
    @Column(name = "file_sync")
    private boolean fileSync;
    @Column(name = "file_sync_status", length = 24)
    private String fileSyncStatus;
    @Column(name = "disconnected_at")
    private Instant disconnectedAt;

    protected SlackChannelRow() {
    }
}
