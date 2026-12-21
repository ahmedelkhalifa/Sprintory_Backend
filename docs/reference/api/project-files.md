# Project files — REST reference

9 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/projects/{projectId}/files` | [List the project's files, searched by name (order: newest, name or size)](#operation-1) | 200 |
| POST | `/api/v1/projects/{projectId}/files` | [Upload up to 5 files of 20 MB each (not Viewers)](#operation-2) | 201 |
| PATCH | `/api/v1/project-files/{fileId}` | [Rename or describe a file (its uploader, or the Project Manager)](#operation-3) | 200 |
| DELETE | `/api/v1/project-files/{fileId}` | [Delete a file from the project and every task (its uploader, or the Project Manager)](#operation-4) | 204 |
| GET | `/api/v1/project-files/{fileId}` | [Download a file](#operation-5) | 200 |
| GET | `/api/v1/project-files/{fileId}/preview` | [Show an image file, for thumbnails](#operation-6) | 200 |
| GET | `/api/v1/project-files/{fileId}/tasks` | [List the tasks a file is attached to](#operation-7) | 200 |
| POST | `/api/v1/project-files/{fileId}/tasks` | [Attach a file to chosen tasks or to a sprint's tasks (not Viewers)](#operation-8) | 200 |
| DELETE | `/api/v1/project-files/{fileId}/tasks/{taskId}` | [Detach a file from one task (not Viewers)](#operation-9) | 204 |

## Operation 1

**GET `/api/v1/projects/{projectId}/files`** — List the project's files, searched by name (order: newest, name or size).

Handler: [ProjectFileController.list](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L59). Return declaration: `PageResponse<ProjectFileResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [ProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileResponse.java#L12). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `q` | `String` `@RequestParam(required = false)` |
| `order` | `String` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [AttachmentService.listProjectFiles](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L176).

## Operation 2

**POST `/api/v1/projects/{projectId}/files`** — Upload up to 5 files of 20 MB each (not Viewers).

Handler: [ProjectFileController.upload](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L71). Return declaration: `ResponseEntity<List<ProjectFileResponse>>` — [ProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileResponse.java#L12). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `files` | `List<MultipartFile>` `@Parameter(hidden = true) @RequestParam(name = "files", required = false)` |

Direct domain delegate(s): [AttachmentService.uploadProjectFiles](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L190).

## Operation 3

**PATCH `/api/v1/project-files/{fileId}`** — Rename or describe a file (its uploader, or the Project Manager).

Handler: [ProjectFileController.update](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L86). Return declaration: `ProjectFileResponse` — [ProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileResponse.java#L12). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |
| `request` | `UpdateProjectFileRequest` — [UpdateProjectFileRequest](../../../src/main/java/team/sprintory_backend/attachment/dto/UpdateProjectFileRequest.java#L10) `@Valid @org.springframework.web.bind.annotation.RequestBody` |

Direct domain delegate(s): [AttachmentService.updateProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L210).

## Operation 4

**DELETE `/api/v1/project-files/{fileId}`** — Delete a file from the project and every task (its uploader, or the Project Manager).

Handler: [ProjectFileController.delete](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L95). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.deleteProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L231).

## Operation 5

**GET `/api/v1/project-files/{fileId}`** — Download a file.

Handler: [ProjectFileController.download](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L104). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.downloadProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L249).

## Operation 6

**GET `/api/v1/project-files/{fileId}/preview`** — Show an image file, for thumbnails.

Handler: [ProjectFileController.preview](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L115). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.previewProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L255).

## Operation 7

**GET `/api/v1/project-files/{fileId}/tasks`** — List the tasks a file is attached to.

Handler: [ProjectFileController.tasks](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L125). Return declaration: `List<ProjectFileTask>` — [ProjectFileTask](../../../src/main/java/team/sprintory_backend/attachment/dto/ProjectFileTask.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.projectFileTasks](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L272).

## Operation 8

**POST `/api/v1/project-files/{fileId}/tasks`** — Attach a file to chosen tasks or to a sprint's tasks (not Viewers).

Handler: [ProjectFileController.attach](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L132). Return declaration: `AttachProjectFileResponse` — [AttachProjectFileResponse](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachProjectFileResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |
| `request` | `AttachProjectFileRequest` — [AttachProjectFileRequest](../../../src/main/java/team/sprintory_backend/attachment/dto/AttachProjectFileRequest.java#L13) `@Valid @org.springframework.web.bind.annotation.RequestBody` |

Direct domain delegate(s): [AttachmentService.attachProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L286).

## Operation 9

**DELETE `/api/v1/project-files/{fileId}/tasks/{taskId}`** — Detach a file from one task (not Viewers).

Handler: [ProjectFileController.detach](../../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java#L141). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `fileId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [AttachmentService.detachProjectFile](../../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java#L324).
