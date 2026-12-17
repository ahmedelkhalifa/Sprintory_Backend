package team.sprintory_backend.slack.repositories;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.slack.dto.SlackChannel;
import team.sprintory_backend.slack.models.SlackChannelRow;

import java.util.List;

/** Ordinary settings reads use Spring Data. Mutations and fenced claims stay in SlackStore. */
public interface SlackChannelRepository extends Repository<SlackChannelRow, Long> {
    @Query("""
            select new team.sprintory_backend.slack.dto.SlackChannel(
                c.id, c.teamId, c.teamName, c.channelId, c.channelName, c.connectedById,
                c.connectedByName, c.connectedAt, c.configurationUrl, c.status, c.sprintEvents,
                c.taskDone, c.projectLifecycle, c.taskCreatedAssigned, c.includeSubtasks,
                c.fileSync, c.fileSyncStatus)
            from SlackChannelRow c
            where c.projectId = :projectId and c.disconnectedAt is null
            order by c.id
            """)
    List<SlackChannel> findChannels(@Param("projectId") long projectId);
}
