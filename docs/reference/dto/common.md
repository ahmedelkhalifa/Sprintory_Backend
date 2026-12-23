# common — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## PageResponse

Record — [team.sprintory_backend.common.dto.PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `content` | `List<T>` | — |
| `page` | `int` | — |
| `size` | `int` | — |
| `totalElements` | `long` | — |
| `totalPages` | `int` | — |

## UserRef

Record — [team.sprintory_backend.common.dto.UserRef](../../../src/main/java/team/sprintory_backend/common/dto/UserRef.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
