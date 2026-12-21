package team.sprintory_backend.chat.dto;

import java.time.Instant;
import java.util.List;

public record ChatChannelResponse(Long id, Long projectId, String name, boolean defaultChannel,
                                  Instant archivedAt, Instant createdAt, boolean canPost,
                                  Long lastReadMessageId, long unreadCount) {
    public record Channels(Long defaultChannelId, boolean canManage, long unreadCount,
                           List<ChatChannelResponse> channels) {}
    public record NameRequest(String name) {}
    public record ReadRequest(Long throughMessageId) {}
    public record ReadResponse(Long channelId, Long lastReadMessageId, long unreadCount,
                               long projectUnreadCount) {}
    public record ProjectUnread(Long projectId, long unreadCount) {}
    public record WorkspaceUnread(List<ProjectUnread> projects) {}
}
