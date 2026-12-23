# Avatars and logos — REST reference

9 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/users/{userId}/avatar` | [Show a user's avatar (themself, and people sharing a workspace)](#operation-1) | 200 |
| PUT | `/api/v1/users/me/avatar` | [Set my avatar: PNG, JPEG or WebP up to 5 MB](#operation-2) | 204 |
| DELETE | `/api/v1/users/me/avatar` | [Remove my avatar](#operation-3) | 204 |
| GET | `/api/v1/projects/{projectId}/logo` | [Show a project's logo](#operation-4) | 200 |
| PUT | `/api/v1/projects/{projectId}/logo` | [Set a project's logo (Project Manager, workspace admins)](#operation-5) | 204 |
| DELETE | `/api/v1/projects/{projectId}/logo` | [Remove a project's logo (Project Manager, workspace admins)](#operation-6) | 204 |
| GET | `/api/v1/workspaces/{workspaceId}/logo` | [Show a workspace's logo](#operation-7) | 200 |
| PUT | `/api/v1/workspaces/{workspaceId}/logo` | [Set a workspace's logo (workspace admins)](#operation-8) | 204 |
| DELETE | `/api/v1/workspaces/{workspaceId}/logo` | [Remove a workspace's logo (workspace admins)](#operation-9) | 204 |

## Operation 1

**GET `/api/v1/users/{userId}/avatar`** — Show a user's avatar (themself, and people sharing a workspace).

Handler: [ImageController.avatar](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L52). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `userId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ImageService.avatar](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L59).

## Operation 2

**PUT `/api/v1/users/me/avatar`** — Set my avatar: PNG, JPEG or WebP up to 5 MB.

Handler: [ImageController.setAvatar](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L61). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `file` | `MultipartFile` `@Parameter(hidden = true) @RequestParam(name = "file", required = false)` |

Direct domain delegate(s): [ImageService.setAvatar](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L49).

## Operation 3

**DELETE `/api/v1/users/me/avatar`** — Remove my avatar.

Handler: [ImageController.removeAvatar](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L71). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [ImageService.removeAvatar](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L54).

## Operation 4

**GET `/api/v1/projects/{projectId}/logo`** — Show a project's logo.

Handler: [ImageController.projectLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L80). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ImageService.projectLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L81).

## Operation 5

**PUT `/api/v1/projects/{projectId}/logo`** — Set a project's logo (Project Manager, workspace admins).

Handler: [ImageController.setProjectLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L89). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `file` | `MultipartFile` `@Parameter(hidden = true) @RequestParam(name = "file", required = false)` |

Direct domain delegate(s): [ImageService.setProjectLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L69).

## Operation 6

**DELETE `/api/v1/projects/{projectId}/logo`** — Remove a project's logo (Project Manager, workspace admins).

Handler: [ImageController.removeProjectLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L101). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ImageService.removeProjectLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L75).

## Operation 7

**GET `/api/v1/workspaces/{workspaceId}/logo`** — Show a workspace's logo.

Handler: [ImageController.workspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L111). Return declaration: `ResponseEntity<Resource>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ImageService.workspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L104).

## Operation 8

**PUT `/api/v1/workspaces/{workspaceId}/logo`** — Set a workspace's logo (workspace admins).

Handler: [ImageController.setWorkspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L120). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |
| `file` | `MultipartFile` `@Parameter(hidden = true) @RequestParam(name = "file", required = false)` |

Direct domain delegate(s): [ImageService.setWorkspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L92).

## Operation 9

**DELETE `/api/v1/workspaces/{workspaceId}/logo`** — Remove a workspace's logo (workspace admins).

Handler: [ImageController.removeWorkspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java#L131). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `workspaceId` | `Long` `@PathVariable` |

Direct domain delegate(s): [ImageService.removeWorkspaceLogo](../../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java#L98).
