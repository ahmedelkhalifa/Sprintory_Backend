# GitHub integration — REST reference

7 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/integrations/github` | [Get the GitHub settings and connected repositories of a project](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/integrations/github/authorize` | [Finish the GitHub authorization and list the repositories I can connect (Project Manager / workspace admin)](#operation-2) | 200 |
| POST | `/api/v1/projects/{projectId}/integrations/github/repositories` | [Connect a repository (Project Manager / workspace admin)](#operation-3) | 201 |
| DELETE | `/api/v1/projects/{projectId}/integrations/github/repositories/{connectionId}` | [Disconnect a repository (Project Manager / workspace admin)](#operation-4) | 204 |
| PATCH | `/api/v1/projects/{projectId}/integrations/github` | [Switch auto-move on merge and branch commit links (Project Manager / workspace admin)](#operation-5) | 200 |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}/github-links` | [List the branches, pull requests and commits of a task, newest first](#operation-6) | 200 |
| POST | `/api/v1/integrations/github/webhook` | [Receive a GitHub webhook delivery (GitHub only)](#operation-7) | 202, 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/integrations/github`** — Get the GitHub settings and connected repositories of a project.

Handler: [GitHubIntegrationController.settings](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L41). Return declaration: `GitHubSettingsResponse` — [GitHubSettingsResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubSettingsResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [GitHubIntegrationService.settings](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L63).

## Operation 2

**POST `/api/v1/projects/{projectId}/integrations/github/authorize`** — Finish the GitHub authorization and list the repositories I can connect (Project Manager / workspace admin).

Handler: [GitHubIntegrationController.authorize](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L49). Return declaration: `GitHubAuthorizeResponse` — [GitHubAuthorizeResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubAuthorizeResponse.java#L8). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `GitHubAuthorizeRequest` — [GitHubAuthorizeRequest](../../../src/main/java/team/sprintory_backend/github/dto/GitHubAuthorizeRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [GitHubIntegrationService.authorize](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L72).

## Operation 3

**POST `/api/v1/projects/{projectId}/integrations/github/repositories`** — Connect a repository (Project Manager / workspace admin).

Handler: [GitHubIntegrationController.connect](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L58). Return declaration: `ResponseEntity<RepositoryConnectionResponse>` — [RepositoryConnectionResponse](../../../src/main/java/team/sprintory_backend/github/dto/RepositoryConnectionResponse.java#L9). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `ConnectRepositoryRequest` — [ConnectRepositoryRequest](../../../src/main/java/team/sprintory_backend/github/dto/ConnectRepositoryRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [GitHubIntegrationService.connect](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L92).

## Operation 4

**DELETE `/api/v1/projects/{projectId}/integrations/github/repositories/{connectionId}`** — Disconnect a repository (Project Manager / workspace admin).

Handler: [GitHubIntegrationController.disconnect](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L68). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `connectionId` | `Long` `@PathVariable` |

Direct domain delegate(s): [GitHubIntegrationService.disconnect](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L115).

## Operation 5

**PATCH `/api/v1/projects/{projectId}/integrations/github`** — Switch auto-move on merge and branch commit links (Project Manager / workspace admin).

Handler: [GitHubIntegrationController.setAutoMove](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L77). Return declaration: `GitHubSettingsResponse` — [GitHubSettingsResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubSettingsResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `request` | `AutoMoveRequest` — [AutoMoveRequest](../../../src/main/java/team/sprintory_backend/github/dto/AutoMoveRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [GitHubIntegrationService.setAutoMove](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L127).

## Operation 6

**GET `/api/v1/projects/{projectId}/tasks/{taskId}/github-links`** — List the branches, pull requests and commits of a task, newest first.

Handler: [GitHubIntegrationController.links](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java#L86). Return declaration: `PageResponse<GitHubLinkResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [GitHubLinkResponse](../../../src/main/java/team/sprintory_backend/github/dto/GitHubLinkResponse.java#L10). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [GitHubIntegrationService.links](../../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java#L152).

## Operation 7

**POST `/api/v1/integrations/github/webhook`** — Receive a GitHub webhook delivery (GitHub only).

Handler: [GitHubWebhookController.receive](../../../src/main/java/team/sprintory_backend/github/controllers/GitHubWebhookController.java#L30). Return declaration: `ResponseEntity<Void>`. Success status: 202, 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `event` | `String` `@RequestHeader(name = "X-GitHub-Event", required = false)` |
| `deliveryId` | `String` `@RequestHeader(name = "X-GitHub-Delivery", required = false)` |
| `signature` | `String` `@RequestHeader(name = "X-Hub-Signature-256", required = false)` |
| `body` | `byte[]` `@RequestBody(required = false)` |

Direct domain delegate(s): [GitHubWebhookService.receive](../../../src/main/java/team/sprintory_backend/github/services/GitHubWebhookService.java#L53).
