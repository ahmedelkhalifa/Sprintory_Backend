# Sprints — REST reference

19 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/sprint-length` | [Get the default sprint length of a project](#operation-1) | 200 |
| PUT | `/api/v1/projects/{projectId}/sprint-length` | [Change the default sprint length of a project (Project Manager / workspace admin)](#operation-2) | 200 |
| GET | `/api/v1/projects/{projectId}/sprints` | [List the sprints of a project](#operation-3) | 200 |
| GET | `/api/v1/projects/{projectId}/sprints/history` | [List past sprints, newest first](#operation-4) | 200 |
| POST | `/api/v1/projects/{projectId}/sprints` | [Create a sprint (Scrum Master)](#operation-5) | 201 |
| GET | `/api/v1/sprints/{sprintId}` | [Get a sprint](#operation-6) | 200 |
| PATCH | `/api/v1/sprints/{sprintId}` | [Change a sprint (Scrum Master)](#operation-7) | 200 |
| DELETE | `/api/v1/sprints/{sprintId}` | [Delete a planned sprint (Scrum Master)](#operation-8) | 204 |
| POST | `/api/v1/sprints/{sprintId}/start` | [Start a sprint (Scrum Master)](#operation-9) | 200 |
| GET | `/api/v1/sprints/{sprintId}/close-preview` | [Preview what closing a sprint would do](#operation-10) | 200 |
| POST | `/api/v1/sprints/{sprintId}/complete` | [Close the active sprint (Scrum Master)](#operation-11) | 200 |
| POST | `/api/v1/sprints/{sprintId}/cancel` | [Cancel the active sprint (Product Owner / Project Manager)](#operation-12) | 200 |
| POST | `/api/v1/projects/{projectId}/sprints/move` | [Move a task into, within or out of a sprint (Scrum Master)](#operation-13) | 204 |
| GET | `/api/v1/sprints/{sprintId}/capacity-suggestion` | [Get the suggested capacity of a sprint](#operation-14) | 200 |
| PUT | `/api/v1/sprints/{sprintId}/availability/{userId}` | [Set a person's available days in a sprint (Scrum Master)](#operation-15) | 200 |
| GET | `/api/v1/sprints/{sprintId}/commitment` | [List the tasks committed at the start of a sprint](#operation-16) | 200 |
| GET | `/api/v1/sprints/{sprintId}/burndown` | [Get the burndown of a sprint](#operation-17) | 200 |
| GET | `/api/v1/projects/{projectId}/velocity` | [Get the velocity of the last completed sprints](#operation-18) | 200 |
| GET | `/api/v1/sprints/{sprintId}/scope-history` | [List the scope changes of a sprint](#operation-19) | 200 |

## Operation 1

**GET `/api/v1/projects/{projectId}/sprint-length`** — Get the default sprint length of a project.

Handler: [SprintController.getSprintLength](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L27). Return declaration: `SprintLengthResponse` — [SprintLengthResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintLengthResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.projectSprintLength](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L80).

## Operation 2

**PUT `/api/v1/projects/{projectId}/sprint-length`** — Change the default sprint length of a project (Project Manager / workspace admin).

Handler: [SprintController.sprintLength](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L34). Return declaration: `SprintLengthResponse` — [SprintLengthResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintLengthResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `body` | `SprintLengthRequest` — [SprintLengthRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintLengthRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.setProjectSprintLength](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L87).

## Operation 3

**GET `/api/v1/projects/{projectId}/sprints`** — List the sprints of a project.

Handler: [SprintController.list](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L42). Return declaration: `List<SprintResponse>` — [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.list](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L98).

## Operation 4

**GET `/api/v1/projects/{projectId}/sprints/history`** — List past sprints, newest first.

Handler: [SprintController.history](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L48). Return declaration: `PageResponse<SprintResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [SprintService.history](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L107).

## Operation 5

**POST `/api/v1/projects/{projectId}/sprints`** — Create a sprint (Scrum Master).

Handler: [SprintController.create](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L55). Return declaration: `ResponseEntity<SprintResponse>` — [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `body` | `SprintRequest` — [SprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.create](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L136).

## Operation 6

**GET `/api/v1/sprints/{sprintId}`** — Get a sprint.

Handler: [SprintController.get](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L63). Return declaration: `SprintResponse` — [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.get](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L119).

## Operation 7

**PATCH `/api/v1/sprints/{sprintId}`** — Change a sprint (Scrum Master).

Handler: [SprintController.update](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L69). Return declaration: `SprintResponse` — [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `body` | `SprintRequest` — [SprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.update](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L151).

## Operation 8

**DELETE `/api/v1/sprints/{sprintId}`** — Delete a planned sprint (Scrum Master).

Handler: [SprintController.delete](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L76). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.delete](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L174).

## Operation 9

**POST `/api/v1/sprints/{sprintId}/start`** — Start a sprint (Scrum Master).

Handler: [SprintController.start](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L83). Return declaration: `SprintResponse` — [SprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `body` | `StartSprintRequest` — [StartSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/StartSprintRequest.java#L6) `@RequestBody(required = false) @Valid` |

Direct domain delegate(s): [SprintService.start](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L190).

## Operation 10

**GET `/api/v1/sprints/{sprintId}/close-preview`** — Preview what closing a sprint would do.

Handler: [SprintController.closePreview](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L90). Return declaration: `CloseSprintPreviewResponse` — [CloseSprintPreviewResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CloseSprintPreviewResponse.java#L15). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.closePreview](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L439).

## Operation 11

**POST `/api/v1/sprints/{sprintId}/complete`** — Close the active sprint (Scrum Master).

Handler: [SprintController.complete](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L97). Return declaration: `CompleteSprintResponse` — [CompleteSprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintResponse.java#L3). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `body` | `CompleteSprintRequest` — [CompleteSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintRequest.java#L12) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.complete](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L290).

## Operation 12

**POST `/api/v1/sprints/{sprintId}/cancel`** — Cancel the active sprint (Product Owner / Project Manager).

Handler: [SprintController.cancel](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L104). Return declaration: `CompleteSprintResponse` — [CompleteSprintResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CompleteSprintResponse.java#L3). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `body` | `CancelSprintRequest` — [CancelSprintRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/CancelSprintRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.cancel](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L344).

## Operation 13

**POST `/api/v1/projects/{projectId}/sprints/move`** — Move a task into, within or out of a sprint (Scrum Master).

Handler: [SprintController.move](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L111). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `body` | `MoveSprintTaskRequest` — [MoveSprintTaskRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/MoveSprintTaskRequest.java#L5) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.move](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L225).

## Operation 14

**GET `/api/v1/sprints/{sprintId}/capacity-suggestion`** — Get the suggested capacity of a sprint.

Handler: [SprintController.capacity](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L119). Return declaration: `CapacitySuggestionResponse` — [CapacitySuggestionResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CapacitySuggestionResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.suggestion](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L493).

## Operation 15

**PUT `/api/v1/sprints/{sprintId}/availability/{userId}`** — Set a person's available days in a sprint (Scrum Master).

Handler: [SprintController.availability](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L126). Return declaration: `CapacitySuggestionResponse` — [CapacitySuggestionResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/CapacitySuggestionResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `userId` | `Long` `@PathVariable` |
| `body` | `AvailabilityRequest` — [AvailabilityRequest](../../../src/main/java/team/sprintory_backend/sprint/dto/AvailabilityRequest.java#L5) `@Valid @RequestBody` |

Direct domain delegate(s): [SprintService.setAvailability](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L537).

## Operation 16

**GET `/api/v1/sprints/{sprintId}/commitment`** — List the tasks committed at the start of a sprint.

Handler: [SprintController.commitment](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L133). Return declaration: `List<SprintCommitmentResponse>` — [SprintCommitmentResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintCommitmentResponse.java#L5). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [SprintService.committedItems](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L597).

## Operation 17

**GET `/api/v1/sprints/{sprintId}/burndown`** — Get the burndown of a sprint.

Handler: [SprintController.burndown](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L140). Return declaration: `BurndownResponse` — [BurndownResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/BurndownResponse.java#L12). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `unit` | `String` `@RequestParam(required = false)` |
| `days` | `String` `@RequestParam(required = false)` |

Direct domain delegate(s): [SprintService.burndown](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L556).

## Operation 18

**GET `/api/v1/projects/{projectId}/velocity`** — Get the velocity of the last completed sprints.

Handler: [SprintController.velocity](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L147). Return declaration: `VelocityResponse` — [VelocityResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/VelocityResponse.java#L9). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `limit` | `int` `@RequestParam(defaultValue = "6")` |

Direct domain delegate(s): [SprintService.velocity](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L513).

## Operation 19

**GET `/api/v1/sprints/{sprintId}/scope-history`** — List the scope changes of a sprint.

Handler: [SprintController.scopeHistory](../../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java#L154). Return declaration: `PageResponse<SprintScopeChangeResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [SprintScopeChangeResponse](../../../src/main/java/team/sprintory_backend/sprint/dto/SprintScopeChangeResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [SprintService.scopeHistory](../../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java#L589).
