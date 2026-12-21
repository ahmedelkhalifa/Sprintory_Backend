# Retrospectives — REST reference

9 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/sprints/{sprintId}/retro` | [Open the retrospective of an ended sprint (Project Manager / Product Owner / Scrum Master)](#operation-1) | 200, 201 |
| GET | `/api/v1/retros/{retroId}` | [Get a retrospective with its cards and action items](#operation-2) | 200 |
| POST | `/api/v1/retros/{retroId}/items` | [Add a card (not Viewers)](#operation-3) | 201 |
| PATCH | `/api/v1/retro-items/{itemId}` | [Edit my card](#operation-4) | 200 |
| DELETE | `/api/v1/retro-items/{itemId}` | [Delete my card, or anyone's (Project Manager / Product Owner / Scrum Master)](#operation-5) | 204 |
| POST | `/api/v1/retro-items/{itemId}/votes` | [Vote for a card (not Viewers)](#operation-6) | 200 |
| POST | `/api/v1/retros/{retroId}/actions` | [Add an action item as a task (Project Manager / Product Owner / Scrum Master)](#operation-7) | 201 |
| POST | `/api/v1/retros/{retroId}/close` | [Close a retrospective (Project Manager / Product Owner / Scrum Master)](#operation-8) | 200 |
| DELETE | `/api/v1/retro-items/{itemId}/votes` | [Remove my vote from a card (not Viewers)](#operation-9) | 200 |

## Operation 1

**POST `/api/v1/sprints/{sprintId}/retro`** — Open the retrospective of an ended sprint (Project Manager / Product Owner / Scrum Master).

Handler: [RetroController.open](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L39). Return declaration: `ResponseEntity<RetroResponse>` — [RetroResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L16). Success status: 200, 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `sprintId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.open](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L108).

## Operation 2

**GET `/api/v1/retros/{retroId}`** — Get a retrospective with its cards and action items.

Handler: [RetroController.get](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L50). Return declaration: `RetroResponse` — [RetroResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `retroId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.get](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L131).

## Operation 3

**POST `/api/v1/retros/{retroId}/items`** — Add a card (not Viewers).

Handler: [RetroController.addItem](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L57). Return declaration: `ResponseEntity<RetroItemResponse>` — [RetroItemResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroItemResponse.java#L14). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `retroId` | `Long` `@PathVariable` |
| `request` | `RetroItemRequest` — [RetroItemRequest](../../../src/main/java/team/sprintory_backend/retro/dto/RetroItemRequest.java#L11) `@Valid @RequestBody` |

Direct domain delegate(s): [RetroService.addItem](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L143).

## Operation 4

**PATCH `/api/v1/retro-items/{itemId}`** — Edit my card.

Handler: [RetroController.editItem](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L67). Return declaration: `RetroItemResponse` — [RetroItemResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroItemResponse.java#L14). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `itemId` | `Long` `@PathVariable` |
| `request` | `CommentRequest` — [CommentRequest](../../../src/main/java/team/sprintory_backend/comment/dto/CommentRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [RetroService.editItem](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L167).

## Operation 5

**DELETE `/api/v1/retro-items/{itemId}`** — Delete my card, or anyone's (Project Manager / Product Owner / Scrum Master).

Handler: [RetroController.deleteItem](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L75). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `itemId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.deleteItem](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L198).

## Operation 6

**POST `/api/v1/retro-items/{itemId}/votes`** — Vote for a card (not Viewers).

Handler: [RetroController.vote](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L84). Return declaration: `RetroVoteResponse` — [RetroVoteResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroVoteResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `itemId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.vote](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L219).

## Operation 7

**POST `/api/v1/retros/{retroId}/actions`** — Add an action item as a task (Project Manager / Product Owner / Scrum Master).

Handler: [RetroController.createAction](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L91). Return declaration: `ResponseEntity<RetroActionResponse>` — [RetroActionResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionResponse.java#L11). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `retroId` | `Long` `@PathVariable` |
| `request` | `RetroActionRequest` — [RetroActionRequest](../../../src/main/java/team/sprintory_backend/retro/dto/RetroActionRequest.java#L12) `@Valid @RequestBody` |

Direct domain delegate(s): [RetroService.createAction](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L260).

## Operation 8

**POST `/api/v1/retros/{retroId}/close`** — Close a retrospective (Project Manager / Product Owner / Scrum Master).

Handler: [RetroController.close](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L102). Return declaration: `RetroResponse` — [RetroResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroResponse.java#L16). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `retroId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.close](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L298).

## Operation 9

**DELETE `/api/v1/retro-items/{itemId}/votes`** — Remove my vote from a card (not Viewers).

Handler: [RetroController.unvote](../../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java#L109). Return declaration: `RetroVoteResponse` — [RetroVoteResponse](../../../src/main/java/team/sprintory_backend/retro/dto/RetroVoteResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `itemId` | `Long` `@PathVariable` |

Direct domain delegate(s): [RetroService.unvote](../../../src/main/java/team/sprintory_backend/retro/services/RetroService.java#L240).
