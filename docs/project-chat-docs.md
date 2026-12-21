# Project chat and channels

## Channels and authorization
Every project has permanent General; V42 backfilled all existing messages and initialized old history as read. New projects and new membership cursors are maintained by database triggers. All actual project members with VIEW_WORK see channels; workspace admin alone is insufficient. EDIT_SETTINGS plus actual membership creates/renames/archives/restores channels in a writable project. Names are trimmed, single-line, case-insensitively unique per project, max 60; archived names remain reserved. General cannot be renamed or archived. Archived channels are read-only, not deleted. COMMENT grants posting/editing one's own messages; COMMENT with MODERATE_COMMENTS permits deleting other users' messages, never editing them. Closed-project state blocks content writes.

## REST and live messages
The channel list includes permissions, default ID, unread count and last-read cursor. Read history by channel with before=message ID for older pages (limit 1–100); use at=message ID for an inclusive historical anchor, not both. The single-message endpoint includes deleted tombstones. Legacy REST without channel ID resolves only to General. Mark read with throughMessageId from that channel; cursor advances monotonically and excludes own/deleted messages from unread. Archived channels do not count in active totals; restore retains cursor. Rejoining begins with a fresh cursor. Privacy and scope are enforced server-side.

1. POST /api/v1/chat/socket-token to obtain a short-lived 120-second purpose-limited JWT for STOMP CONNECT.
2. Native /ws/chat endpoint under the API host; send Authorization: Bearer token in STOMP CONNECT. Request a fresh token for each reconnect.
3. Subscribe /topic/projects/{projectId}/chat/channels/{channelId} for committed channel events, /topic/projects/{projectId}/chat/channels for metadata invalidation, /user/queue/errors for your own rejected actions.
4. Send to /app/projects/{projectId}/chat/channels/{channelId}.send with content (TipTap JSON); .edit with messageId/content; .delete with messageId. Mutations are authorized in ChatService and broadcast only AFTER_COMMIT.
5. The event has type CREATED/EDITED/DELETED, projectId, channelId, defaultChannel and message. Metadata CHANNEL_CHANGED contains IDs only. Legacy topic /topic/projects/{projectId}/chat and .send/.edit/.delete are General only. Membership and channel scope rechecked on subscription and outbound delivery. Broker is ephemeral: REST reload after reconnect, deduplicate by message ID.

## Notifications and unread
Bell mentions carry CHAT target with channel and message IDs; opening rechecks current access and supports deleted message tombstones. Older notifications with no snapshots retain PROJECT target. Unread cursor is personal and independent of bell notification read state. Meta events tell clients to refetch counts; never broadcast another user's counts. Historical anchor navigation does not imply later content has been read. No private channels, DMs, Slack chat sync, hard deletion or AI chat in this module.

## Implementation reference

- REST: [Chat](reference/api/chat.md).
- [chat DTOs and enums](reference/dto/chat.md).
- [ChatChannelService](../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java).
- [ChatService](../src/main/java/team/sprintory_backend/chat/services/ChatService.java).
- [ChatStompController](../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java).
- [ChatStompSecurityInterceptor](../src/main/java/team/sprintory_backend/chat/websocket/ChatStompSecurityInterceptor.java).
- [ChatEventBroadcaster](../src/main/java/team/sprintory_backend/chat/events/ChatEventBroadcaster.java).
- [ChatReadRepository](../src/main/java/team/sprintory_backend/chat/repositories/ChatReadRepository.java).
- Related: [mentions-docs](mentions-docs.md), [notifications-docs](notifications-docs.md), [realtime-work-docs](realtime-work-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
