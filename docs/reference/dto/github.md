# github — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AutoMoveRequest

Record — [team.sprintory_backend.github.dto.AutoMoveRequest](../../../src/main/java/team/sprintory_backend/github/dto/AutoMoveRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `autoMove` | `Boolean` | — |
| `branchCommits` | `Boolean` | — |

## ConnectRepositoryRequest

Record — [team.sprintory_backend.github.dto.ConnectRepositoryRequest](../../../src/main/java/team/sprintory_backend/github/dto/ConnectRepositoryRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `connectToken` | `String` | `@NotBlank` |
| `repositoryId` | `Long` | `@NotNull` |

## GitHubAuthorizeRequest

Record — [team.sprintory_backend.github.dto.GitHubAuthorizeRequest](../../../src/main/java/team/sprintory_backend/github/dto/GitHubAuthorizeRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `code` | `String` | `@NotBlank` |

## GitHubAuthorizeResponse

Record — [team.sprintory_backend.github.dto.GitHubAuthorizeResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubAuthorizeResponse.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `connectToken` | `String` | — |
| `repositories` | `List<Repository>` | — |

## GitHubAuthorizeResponse.Repository

Record — [team.sprintory_backend.github.dto.GitHubAuthorizeResponse.Repository](../../../src/main/java/team/sprintory_backend/github/dto/GitHubAuthorizeResponse.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `repositoryId` | `Long` | — |
| `fullName` | `String` | — |
| `privateRepository` | `boolean` | `@JsonProperty("private")` |
| `alreadyConnected` | `boolean` | — |

## GitHubLinkResponse

Record — [team.sprintory_backend.github.dto.GitHubLinkResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubLinkResponse.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `type` | `GitHubLinkType` | — |
| `title` | `String` | — |
| `number` | `Integer` | — |
| `state` | `PullRequestState` | — |
| `author` | `String` | — |
| `url` | `String` | — |
| `repository` | `String` | — |
| `repositoryDisconnected` | `boolean` | — |
| `occurredAt` | `Instant` | — |

## GitHubSettingsResponse

Record — [team.sprintory_backend.github.dto.GitHubSettingsResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubSettingsResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `configured` | `boolean` | — |
| `installUrl` | `String` | — |
| `authorizeUrl` | `String` | — |
| `autoMove` | `boolean` | — |
| `branchCommits` | `boolean` | — |
| `canManage` | `boolean` | — |
| `connections` | `List<RepositoryConnectionResponse>` | — |

## PullRequestSummary

Record — [team.sprintory_backend.github.dto.PullRequestSummary](../../../src/main/java/team/sprintory_backend/github/dto/PullRequestSummary.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `number` | `Integer` | — |
| `state` | `PullRequestState` | — |
| `url` | `String` | — |

## RepositoryConnectionResponse

Record — [team.sprintory_backend.github.dto.RepositoryConnectionResponse](../../../src/main/java/team/sprintory_backend/github/dto/RepositoryConnectionResponse.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `repositoryId` | `Long` | — |
| `fullName` | `String` | — |
| `url` | `String` | — |
| `connectedBy` | `UserRef` | — |
| `connectedAt` | `Instant` | — |
| `disconnectedAt` | `Instant` | — |

## DeliveryStatus

Enum — [team.sprintory_backend.github.models.DeliveryStatus](../../../src/main/java/team/sprintory_backend/github/models/DeliveryStatus.java#L4).

Values: `PENDING`, `PROCESSED`, `IGNORED`, `FAILED`.

## GitHubLinkType

Enum — [team.sprintory_backend.github.models.GitHubLinkType](../../../src/main/java/team/sprintory_backend/github/models/GitHubLinkType.java#L4).

Values: `BRANCH`, `COMMIT`, `PULL_REQUEST`.

## PullRequestState

Enum — [team.sprintory_backend.github.models.PullRequestState](../../../src/main/java/team/sprintory_backend/github/models/PullRequestState.java#L4).

Values: `OPEN`, `CLOSED`, `MERGED`.
