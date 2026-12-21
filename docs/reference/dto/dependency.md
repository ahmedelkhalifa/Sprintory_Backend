# dependency — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## DependencyCreateRequest

Record — [team.sprintory_backend.dependency.dto.DependencyCreateRequest](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyCreateRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `blockerId` | `Long` | `@NotNull @Positive` |
| `blockedId` | `Long` | `@NotNull @Positive` |

## DependencyLinkResponse

Record — [team.sprintory_backend.dependency.dto.DependencyLinkResponse](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyLinkResponse.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `task` | `DependencyTaskSummary` | — |

## DependencyResponse

Record — [team.sprintory_backend.dependency.dto.DependencyResponse](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyResponse.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `blocker` | `DependencyTaskSummary` | — |
| `blocked` | `DependencyTaskSummary` | — |

## DependencyTaskSummary

Record — [team.sprintory_backend.dependency.dto.DependencyTaskSummary](../../../src/main/java/team/sprintory_backend/dependency/dto/DependencyTaskSummary.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `statusName` | `String` | — |
| `statusCategory` | `BoardColumnCategory` | — |

## TaskDependenciesResponse

Record — [team.sprintory_backend.dependency.dto.TaskDependenciesResponse](../../../src/main/java/team/sprintory_backend/dependency/dto/TaskDependenciesResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `blocked` | `boolean` | — |
| `blockedBy` | `List<DependencyLinkResponse>` | — |
| `blocks` | `List<DependencyLinkResponse>` | — |
| `openBlockers` | `List<DependencyTaskSummary>` | — |
| `canManage` | `boolean` | — |
