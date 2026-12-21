package team.sprintory_backend.chat.events;

/** Metadata-only invalidation. All counts are calculated separately for the requesting member. */
public record ChatChannelChanged(String type, Long projectId, Long channelId) {
    public ChatChannelChanged(Long projectId, Long channelId) {
        this("CHANNEL_CHANGED", projectId, channelId);
    }
}
