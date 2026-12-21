# Search — REST reference

1 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/search` | [Search the workspaces, projects, teams and tasks I can see](#operation-1) | 200 |

## Operation 1

**GET `/api/v1/search`** — Search the workspaces, projects, teams and tasks I can see.

Handler: [UniversalSearchController.search](../../../src/main/java/team/sprintory_backend/search/controllers/UniversalSearchController.java#L27). Return declaration: `PageResponse<UniversalSearchResult>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [UniversalSearchResult](../../../src/main/java/team/sprintory_backend/search/dto/UniversalSearchResult.java#L7). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `q` | `String` `@RequestParam` |
| `types` | `String` `@RequestParam(required = false)` |
| `workspaceId` | `Long` `@RequestParam(required = false)` |
| `projectId` | `Long` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [UniversalSearchService.search](../../../src/main/java/team/sprintory_backend/search/services/UniversalSearchService.java#L24).
