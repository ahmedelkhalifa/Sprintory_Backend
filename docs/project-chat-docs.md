# Project chat

## Overview

Every project has a chat for quick conversations that don't belong to one task. Messages appear immediately for everyone who has the chat open.

The chat is divided into channels. The **General** channel always exists, and a project can add more, for example "Design" or "Releases". All channels are open to every project member; there are no private channels or direct messages.

## Who can do what

| Action | Who |
| --- | --- |
| Read channels and messages | Every project member |
| Send messages, edit and delete your own | Every project member except Viewers |
| Delete someone else's message | Project Manager |
| Create, rename, archive or restore a channel | Project Manager, and workspace admins who are members of the project |

Nobody can edit another person's message. A workspace admin who is not in the project cannot read its chat.

## How it works

### Channels

General cannot be renamed, archived or deleted. Other channels can be archived when they are no longer needed. An archived channel can still be read, and it can be restored later. Channels are never deleted.

### Messages

Messages use the shared [rich text format](mentions-docs.md) and can mention people and teams. An edited message shows that it was edited. A deleted message stays as a placeholder without its text.

### Unread messages

The server remembers, for each person and channel, the last message they have read. Messages from others after that point are unread. The position only moves forward. Your own messages, deleted messages and archived channels do not count.

Unread chat messages are separate from the notification bell. Only a mention creates a notification.

### Receiving messages live

Live messages use a WebSocket connection with the STOMP protocol. History and channel management use ordinary REST requests.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: POST /api/v1/chat/socket-token
    S-->>C: Token, valid for 2 minutes
    C->>S: Connect to /ws/chat with the token
    C->>S: Subscribe to a channel
    C->>S: Send a message
    S-->>C: Message created (to everyone subscribed)
```

1. Request a socket token. It is used only to open the connection. Ask for a new one before every reconnect.
2. Connect to `/ws/chat` and send `Authorization: Bearer <token>` in the STOMP `CONNECT` frame.
3. Subscribe to the topics below.
4. After a reconnect, load the latest messages through REST, because missed messages are not sent again.

| Purpose | Address |
| --- | --- |
| Receive new, edited and deleted messages | `/topic/projects/{projectId}/chat/channels/{channelId}` |
| Learn that the channel list changed | `/topic/projects/{projectId}/chat/channels` |
| Receive errors about your own messages | `/user/queue/errors` |
| Send, edit or delete a message | `/app/projects/{projectId}/chat/channels/{channelId}.send`, `.edit` or `.delete` |

## Rules and limits

- A message can have at most 10,000 characters.
- A channel name can have at most 60 characters and must be unique in the project, ignoring upper and lower case. Names of archived channels stay reserved.
- The chat is read-only in a completed or archived project and in an archived workspace. Reading positions still move.
- History is loaded in pages of up to 100 messages. Use `before` for older messages, or `at` to open the page around one message, but not both.
- The older chat addresses without a channel still work, but only for General.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/chat/channels` | List the channels with their unread counts |
| `POST /api/v1/projects/{projectId}/chat/channels` | Create a channel |
| `PATCH /api/v1/projects/{projectId}/chat/channels/{channelId}` | Rename a channel |
| `POST /api/v1/projects/{projectId}/chat/channels/{channelId}/archive` | Archive a channel |
| `POST /api/v1/projects/{projectId}/chat/channels/{channelId}/restore` | Restore a channel |
| `GET /api/v1/projects/{projectId}/chat/channels/{channelId}/messages` | Load a page of messages |
| `POST /api/v1/projects/{projectId}/chat/channels/{channelId}/read` | Mark messages as read |
| `GET /api/v1/chat/unread-counts?workspaceId=` | Unread counts for the projects of a workspace |
| `POST /api/v1/chat/socket-token` | Get a token for the live connection |

Example: mark everything up to message 981 as read.

```http
POST /api/v1/projects/12/chat/channels/5/read
Content-Type: application/json

{ "throughMessageId": 981 }
```

All chat endpoints and fields are in the [chat reference](reference/api/chat.md).

## Common errors

The same codes are used for REST requests and for errors sent over the live connection.

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_RICH_TEXT` | The message is empty, too long or not a valid document |
| 400 | `INVALID_MENTION` | Someone mentioned is not in the project |
| 403 | `ACCESS_DENIED` | You are not a member of the project, or your role does not allow this |
| 404 | `RESOURCE_NOT_FOUND` | The project, channel or message does not exist, or you cannot see it |
| 409 | `CONFLICT` | The channel name is taken, the channel is archived or is General, or the project is read-only |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |

## For developers

- **Where the rules are:** [ChatService](../src/main/java/team/sprintory_backend/chat/services/ChatService.java) for messages and [ChatChannelService](../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java) for channels. [ChatStompController](../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java) only passes live messages on to them.
- **Access on the live connection:** [ChatStompSecurityInterceptor](../src/main/java/team/sprintory_backend/chat/websocket/ChatStompSecurityInterceptor.java) checks the token, every subscription and every outgoing message, so a person removed from the project stops receiving messages.
- **Sending:** [ChatEventBroadcaster](../src/main/java/team/sprintory_backend/chat/events/ChatEventBroadcaster.java) sends a message only after the database transaction has been committed.
- **Created by the database:** triggers create the General channel of a new project and the reading positions of a new member.
- **One backend instance:** live messages are distributed in memory. Running several instances would need a shared message broker.
- **Fields:** see the [chat DTOs](reference/dto/chat.md).

**Related guides:** [Rich text and mentions](mentions-docs.md) · [Notifications](notifications-docs.md) · [Live updates](realtime-work-docs.md)
