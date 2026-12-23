# Attachments — REST reference

5 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}/attachments` | [List the files of a task](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/tasks/{taskId}/attachments` | [Upload up to 5 files of 20 MB each (not Viewers)](#operation-2) | 201 |
| GET | `/api/v1/attachments/{attachmentId}` | [Download a file](#operation-3) | 200 |
| GET | `/api/v1/attachments/{attachmentId}/preview` | [Show an image file, for thumbnails](#operation-4) | 200 |
| DELETE | `/api/v1/attachments/{attachmentId}` | [Delete my file, or anyone's (Project Manager)](#operation-5) | 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/tasks/{taskId}/attachments`** — List the files of a task.

Handler: [AttachmentController.list](../../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java#L55). Return declaration: `List<AttachmentResponse>` — [AttachmentResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentResponse.java#L13). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.list](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L100).

## Operation 2

**POST `/api/v1/projects/{projectId}/tasks/{taskId}/attachments`** — Upload up to 5 files of 20 MB each (not Viewers).

Handler: [AttachmentController.upload](../../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java#L66). Return declaration: `ResponseEntity<List<AttachmentResponse>>` — [AttachmentResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachmentResponse.java#L13). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |
| `files` | `List<MultipartFile>` `@Parameter(hidden = true) @RequestParam(name = "files", required = false)` |

Direct domain delegate(s): [AttachmentService.upload](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L121).

## Operation 3

**GET `/api/v1/attachments/{attachmentId}`** — Download a file.

Handler: [AttachmentController.download](../../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java#L82). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `attachmentId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.download](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L141).

## Operation 4

**GET `/api/v1/attachments/{attachmentId}/preview`** — Show an image file, for thumbnails.

Handler: [AttachmentController.preview](../../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java#L93). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `attachmentId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.preview](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L147).

## Operation 5

**DELETE `/api/v1/attachments/{attachmentId}`** — Delete my file, or anyone's (Project Manager).

Handler: [AttachmentController.delete](../../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java#L103). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `attachmentId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.delete](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L157).
