# search — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## SearchResultType

Enum — [team.sprintory_backend.search.dto.SearchResultType](../../../src/main/java/team/sprintory_backend/search/dto/SearchResultType.java#L4).

Values: `WORKSPACE`, `PROJECT`, `TEAM`, `TASK`.

## UniversalSearchFilters

Record — [team.sprintory_backend.search.dto.UniversalSearchFilters](../../../src/main/java/team/sprintory_backend/search/dto/UniversalSearchFilters.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `q` | `String` | — |
| `types` | `Set<SearchResultType>` | — |
| `workspaceId` | `Long` | — |
| `projectId` | `Long` | — |

Constructor handling: [line 12](../../../src/main/java/team/sprintory_backend/search/dto/UniversalSearchFilters.java#L12).

## UniversalSearchResult

Record — [team.sprintory_backend.search.dto.UniversalSearchResult](../../../src/main/java/team/sprintory_backend/search/dto/UniversalSearchResult.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `type` | `SearchResultType` | — |
| `id` | `Long` | — |
| `title` | `String` | — |
| `subtitle` | `String` | — |
| `path` | `String` | — |
| `workspaceId` | `Long` | — |
| `projectId` | `Long` | — |
| `taskKey` | `String` | — |
| `parentKey` | `String` | — |

Constructor handling: [line 19](../../../src/main/java/team/sprintory_backend/search/dto/UniversalSearchResult.java#L19).
