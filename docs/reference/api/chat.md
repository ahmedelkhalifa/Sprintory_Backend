# Chat — REST reference

11 controller operations. Routes and parameter declarations come from the Java source. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/chat/channels` | [List project chat channels and own unread counts](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/chat/channels` | [Create a project chat channel [EDIT_SETTINGS]](#operation-2) | 201 |
| PATCH | `/api/v1/projects/{projectId}/chat/channels/{channelId}` | [Rename an active chat channel [EDIT_SETTINGS]](#operation-3) | 200 |
| POST | `/api/v1/projects/{projectId}/chat/channels/{channelId}/archive` | [Archive a chat channel, keeping its history [EDIT_SETTINGS]](#operation-4) | 200 |
| POST | `/api/v1/projects/{projectId}/chat/channels/{channelId}/restore` | [Restore an archived chat channel [EDIT_SETTINGS]](#operation-5) | 200 |
| POST | `/api/v1/projects/{projectId}/chat/channels/{channelId}/read` | [Advance own channel read position](#operation-6) | 200 |
| GET | `/api/v1/chat/unread-counts` | [List own project chat unread counts in a workspace](#operation-7) | 200 |
| GET | `/api/v1/projects/{projectId}/chat/messages` | [List chat messages, going back from the newest](#operation-8) | 200 |
| GET | `/api/v1/projects/{projectId}/chat/channels/{channelId}/messages` | [List channel messages or anchor history at a message](#operation-9) | 200 |
| GET | `/api/v1/projects/{projectId}/chat/channels/{channelId}/messages/{messageId}` | [Get a channel message](#operation-10) | 200 |
| POST | `/api/v1/chat/socket-token` | [Get the 2-minute token that opens the chat WebSocket](#operation-11) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/chat/channels`** — List project chat channels and own unread counts.

Handler: [ChatChannelController.list](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L19). Return declaration: `ChatChannelResponse.Channels` — [ChatChannelResponse.Channels](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ChatChannelService.list](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L37).

## Operation 2

**POST `/api/v1/projects/{projectId}/chat/channels`** — Create a project chat channel [EDIT_SETTINGS].

Handler: [ChatChannelController.create](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L26). Return declaration: `ChatChannelResponse` — [ChatChannelResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `body` | `ChatChannelResponse.NameRequest` — [ChatChannelResponse.NameRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L11) `@RequestBody` |

Direct domain delegate(s): [ChatChannelService.create](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L42).

## Operation 3

**PATCH `/api/v1/projects/{projectId}/chat/channels/{channelId}`** — Rename an active chat channel [EDIT_SETTINGS].

Handler: [ChatChannelController.rename](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L34). Return declaration: `ChatChannelResponse` — [ChatChannelResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |
| `body` | `ChatChannelResponse.NameRequest` — [ChatChannelResponse.NameRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L11) `@RequestBody` |

Direct domain delegate(s): [ChatChannelService.rename](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L56).

## Operation 4

**POST `/api/v1/projects/{projectId}/chat/channels/{channelId}/archive`** — Archive a chat channel, keeping its history [EDIT_SETTINGS].

Handler: [ChatChannelController.archive](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L42). Return declaration: `ChatChannelResponse` — [ChatChannelResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ChatChannelService.archive](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L72).

## Operation 5

**POST `/api/v1/projects/{projectId}/chat/channels/{channelId}/restore`** — Restore an archived chat channel [EDIT_SETTINGS].

Handler: [ChatChannelController.restore](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L49). Return declaration: `ChatChannelResponse` — [ChatChannelResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ChatChannelService.archive](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L72).

## Operation 6

**POST `/api/v1/projects/{projectId}/chat/channels/{channelId}/read`** — Advance own channel read position.

Handler: [ChatChannelController.read](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L56). Return declaration: `ChatChannelResponse.ReadResponse` — [ChatChannelResponse.ReadResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |
| `body` | `ChatChannelResponse.ReadRequest` — [ChatChannelResponse.ReadRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L12) `@RequestBody` |

Direct domain delegate(s): [ChatChannelService.markRead](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L87).

## Operation 7

**GET `/api/v1/chat/unread-counts`** — List own project chat unread counts in a workspace.

Handler: [ChatChannelController.unread](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java#L64). Return declaration: `ChatChannelResponse.WorkspaceUnread` — [ChatChannelResponse.WorkspaceUnread](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@RequestParam` |

Direct domain delegate(s): [ChatChannelService.workspaceUnread](../../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java#L103).

## Operation 8

**GET `/api/v1/projects/{projectId}/chat/messages`** — List chat messages, going back from the newest.

Handler: [ChatHistoryController.history](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatHistoryController.java#L24). Return declaration: `ChatHistoryResponse` — [ChatHistoryResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatHistoryResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `before` | `Long` `@RequestParam(required = false)` |
| `limit` | `int` `@RequestParam(defaultValue = "50")` |

Direct domain delegate(s): [ChatService.history](../../../src/main/java/team/sprintory_backend/chat/services/ChatService.java#L59).

## Operation 9

**GET `/api/v1/projects/{projectId}/chat/channels/{channelId}/messages`** — List channel messages or anchor history at a message.

Handler: [ChatHistoryController.channelHistory](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatHistoryController.java#L33). Return declaration: `ChatHistoryResponse` — [ChatHistoryResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatHistoryResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |
| `before` | `Long` `@RequestParam(required = false)` |
| `at` | `Long` `@RequestParam(required = false)` |
| `limit` | `int` `@RequestParam(defaultValue = "50")` |

Direct domain delegate(s): [ChatService.history](../../../src/main/java/team/sprintory_backend/chat/services/ChatService.java#L59).

## Operation 10

**GET `/api/v1/projects/{projectId}/chat/channels/{channelId}/messages/{messageId}`** — Get a channel message.

Handler: [ChatHistoryController.message](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatHistoryController.java#L43). Return declaration: `ChatMessageResponse` — [ChatMessageResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatMessageResponse.java#L8). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `channelId` | `Long` `@PathVariable` |
| `messageId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ChatService.get](../../../src/main/java/team/sprintory_backend/chat/services/ChatService.java#L88).

## Operation 11

**POST `/api/v1/chat/socket-token`** — Get the 2-minute token that opens the chat WebSocket.

Handler: [ChatTokenController.issue](../../../src/main/java/team/sprintory_backend/chat/controllers/ChatTokenController.java#L22). Return declaration: `ChatSocketTokenResponse` — [ChatSocketTokenResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatSocketTokenResponse.java#L3). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [JwtService.generateChatSocketToken](../../../src/main/java/team/sprintory_backend/security/jwt/JwtService.java#L43).
