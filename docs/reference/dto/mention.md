# mention — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## MentionablesResponse

Record — [team.sprintory_backend.mention.dto.MentionablesResponse](../../../src/main/java/team/sprintory_backend/mention/dto/MentionablesResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `users` | `List<UserItem>` | — |
| `teams` | `List<TeamItem>` | — |

## MentionablesResponse.TeamItem

Record — [team.sprintory_backend.mention.dto.MentionablesResponse.TeamItem](../../../src/main/java/team/sprintory_backend/mention/dto/MentionablesResponse.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `membersInProject` | `long` | — |

## MentionablesResponse.UserItem

Record — [team.sprintory_backend.mention.dto.MentionablesResponse.UserItem](../../../src/main/java/team/sprintory_backend/mention/dto/MentionablesResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `email` | `String` | — |
