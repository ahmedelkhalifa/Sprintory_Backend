# comment — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## CommentRequest

Record — [team.sprintory_backend.comment.dto.CommentRequest](../../../src/main/java/team/sprintory_backend/comment/dto/CommentRequest.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `body` | `String` | `@NotBlank` |

## CommentResponse

Record — [team.sprintory_backend.comment.dto.CommentResponse](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `taskId` | `Long` | — |
| `author` | `Author` | — |
| `body` | `String` | — |
| `mentions` | `List<MentionName>` | — |
| `createdAt` | `Instant` | — |
| `editedAt` | `Instant` | — |
| `deleted` | `boolean` | — |
| `deletedAt` | `Instant` | — |
| `canEdit` | `boolean` | — |
| `canDelete` | `boolean` | — |

## CommentResponse.Author

Record — [team.sprintory_backend.comment.dto.CommentResponse.Author](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

## CommentResponse.MentionName

Record — [team.sprintory_backend.comment.dto.CommentResponse.MentionName](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L30).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `kind` | `String` | — |
| `id` | `Long` | — |
| `name` | `String` | — |
