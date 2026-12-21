# chat — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## ChatChannelResponse

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `name` | `String` | — |
| `defaultChannel` | `boolean` | — |
| `archivedAt` | `Instant` | — |
| `createdAt` | `Instant` | — |
| `canPost` | `boolean` | — |
| `lastReadMessageId` | `Long` | — |
| `unreadCount` | `long` | — |

## ChatChannelResponse.Channels

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.Channels](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `defaultChannelId` | `Long` | — |
| `canManage` | `boolean` | — |
| `unreadCount` | `long` | — |
| `channels` | `List<ChatChannelResponse>` | — |

## ChatChannelResponse.NameRequest

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.NameRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | — |

## ChatChannelResponse.ProjectUnread

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.ProjectUnread](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L15).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `unreadCount` | `long` | — |

## ChatChannelResponse.ReadRequest

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.ReadRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `throughMessageId` | `Long` | — |

## ChatChannelResponse.ReadResponse

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.ReadResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `channelId` | `Long` | — |
| `lastReadMessageId` | `Long` | — |
| `unreadCount` | `long` | — |
| `projectUnreadCount` | `long` | — |

## ChatChannelResponse.WorkspaceUnread

Record — [team.sprintory_backend.chat.dto.ChatChannelResponse.WorkspaceUnread](../../../src/main/java/team/sprintory_backend/chat/dto/ChatChannelResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projects` | `List<ProjectUnread>` | — |

## ChatEditRequest

Record — [team.sprintory_backend.chat.dto.ChatEditRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatEditRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `messageId` | `Long` | `@NotNull @Positive` |
| `content` | `JsonNode` | `@NotNull` |

## ChatHistoryResponse

Record — [team.sprintory_backend.chat.dto.ChatHistoryResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatHistoryResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `messages` | `List<ChatMessageResponse>` | — |
| `nextBefore` | `Long` | — |
| `hasMore` | `boolean` | — |

## ChatMessageIdRequest

Record — [team.sprintory_backend.chat.dto.ChatMessageIdRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatMessageIdRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `messageId` | `Long` | `@NotNull @Positive` |

## ChatMessageRequest

Record — [team.sprintory_backend.chat.dto.ChatMessageRequest](../../../src/main/java/team/sprintory_backend/chat/dto/ChatMessageRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `content` | `JsonNode` | `@NotNull` |

## ChatMessageResponse

Record — [team.sprintory_backend.chat.dto.ChatMessageResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatMessageResponse.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `channelId` | `Long` | — |
| `authorId` | `Long` | — |
| `authorName` | `String` | — |
| `content` | `JsonNode` | — |
| `createdAt` | `Instant` | — |
| `editedAt` | `Instant` | — |
| `deleted` | `boolean` | — |
| `mentions` | `List<MentionName>` | — |

## ChatMessageResponse.MentionName

Record — [team.sprintory_backend.chat.dto.ChatMessageResponse.MentionName](../../../src/main/java/team/sprintory_backend/chat/dto/ChatMessageResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `kind` | `String` | — |
| `id` | `Long` | — |
| `name` | `String` | — |

## ChatSocketTokenResponse

Record — [team.sprintory_backend.chat.dto.ChatSocketTokenResponse](../../../src/main/java/team/sprintory_backend/chat/dto/ChatSocketTokenResponse.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `token` | `String` | — |
| `expiresInSeconds` | `int` | — |
