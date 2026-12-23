# Comments — REST reference

4 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}/comments` | [List the comments of a task, oldest first](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/tasks/{taskId}/comments` | [Write a comment (not Viewers)](#operation-2) | 201 |
| PATCH | `/api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}` | [Edit my comment](#operation-3) | 200 |
| DELETE | `/api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}` | [Delete my comment, or anyone's (Project Manager)](#operation-4) | 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/tasks/{taskId}/comments`** — List the comments of a task, oldest first.

Handler: [CommentController.list](../../../src/main/java/team/sprintory_backend/comment/controllers/CommentController.java#L37). Return declaration: `PageResponse<CommentResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [CommentResponse](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L10). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [CommentService.list](../../../src/main/java/team/sprintory_backend/comment/services/CommentService.java#L66).

## Operation 2

**POST `/api/v1/projects/{projectId}/tasks/{taskId}/comments`** — Write a comment (not Viewers).

Handler: [CommentController.create](../../../src/main/java/team/sprintory_backend/comment/controllers/CommentController.java#L45). Return declaration: `ResponseEntity<CommentResponse>` — [CommentResponse](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L10). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `request` | `CommentRequest` — [CommentRequest](../../../src/main/java/team/sprintory_backend/comment/dto/CommentRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [CommentService.create](../../../src/main/java/team/sprintory_backend/comment/services/CommentService.java#L87).

## Operation 3

**PATCH `/api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}`** — Edit my comment.

Handler: [CommentController.update](../../../src/main/java/team/sprintory_backend/comment/controllers/CommentController.java#L55). Return declaration: `CommentResponse` — [CommentResponse](../../../src/main/java/team/sprintory_backend/comment/dto/CommentResponse.java#L10). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `commentId` | `Long` `@PathVariable` |
| `request` | `CommentRequest` — [CommentRequest](../../../src/main/java/team/sprintory_backend/comment/dto/CommentRequest.java#L9) `@Valid @RequestBody` |

Direct domain delegate(s): [CommentService.update](../../../src/main/java/team/sprintory_backend/comment/services/CommentService.java#L104).

## Operation 4

**DELETE `/api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}`** — Delete my comment, or anyone's (Project Manager).

Handler: [CommentController.delete](../../../src/main/java/team/sprintory_backend/comment/controllers/CommentController.java#L64). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `commentId` | `Long` `@PathVariable` |

Direct domain delegate(s): [CommentService.delete](../../../src/main/java/team/sprintory_backend/comment/services/CommentService.java#L130).
