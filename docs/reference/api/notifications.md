# Notifications — REST reference

10 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| GET | `/api/v1/notifications/stream` | [Open the live notification stream](#operation-1) | 200 |
| GET | `/api/v1/notifications` | [List my notifications, newest first](#operation-2) | 200 |
| GET | `/api/v1/notifications/unread-count` | [Count my unread notifications](#operation-3) | 200 |
| POST | `/api/v1/notifications/{id}/open` | [Mark a notification as read and get the page it points to](#operation-4) | 200 |
| POST | `/api/v1/notifications/read-all` | [Mark all my notifications as read](#operation-5) | 200 |
| GET | `/api/v1/notification-preferences` | [Get my notification preferences](#operation-6) | 200 |
| PUT | `/api/v1/notification-preferences` | [Change my notification preferences](#operation-7) | 200 |
| GET | `/api/v1/projects/{projectId}/tasks/{taskId}/watch` | [Check whether I watch a task](#operation-8) | 200 |
| PUT | `/api/v1/projects/{projectId}/tasks/{taskId}/watch` | [Watch a task](#operation-9) | 200 |
| DELETE | `/api/v1/projects/{projectId}/tasks/{taskId}/watch` | [Stop watching a task](#operation-10) | 200 |

## Operation 1

**GET `/api/v1/notifications/stream`** — Open the live notification stream.

Handler: [NotificationController.stream](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java#L49). Return declaration: `SseEmitter`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

Mapping conditions: `@GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)`.

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [NotificationStreamService.subscribe](../../../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java#L63).

## Operation 2

**GET `/api/v1/notifications`** — List my notifications, newest first.

Handler: [NotificationController.list](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java#L60). Return declaration: `PageResponse<NotificationResponse>` — [PageResponse](../../../src/main/java/team/sprintory_backend/common/dto/PageResponse.java#L11), [NotificationResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationResponse.java#L12). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `unreadOnly` | `Boolean` `@RequestParam(required = false)` |
| `workspaceId` | `Long` `@RequestParam(required = false)` |
| `page, size` | Spring Pageable (zero-based; default size 20, max 100). Check handler for explicit sort behavior. |

Direct domain delegate(s): [NotificationService.list](../../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java#L108).

## Operation 3

**GET `/api/v1/notifications/unread-count`** — Count my unread notifications.

Handler: [NotificationController.unreadCount](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java#L73). Return declaration: `UnreadCountResponse` — [UnreadCountResponse](../../../src/main/java/team/sprintory_backend/notification/dto/UnreadCountResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [NotificationService.unreadCount](../../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java#L116).

## Operation 4

**POST `/api/v1/notifications/{id}/open`** — Mark a notification as read and get the page it points to.

Handler: [NotificationController.open](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java#L80). Return declaration: `NotificationTargetResponse` — [NotificationTargetResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationTargetResponse.java#L8). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `id` | `Long` `@PathVariable` |

Direct domain delegate(s): [NotificationService.open](../../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java#L126).

## Operation 5

**POST `/api/v1/notifications/read-all`** — Mark all my notifications as read.

Handler: [NotificationController.readAll](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java#L87). Return declaration: `UnreadCountResponse` — [UnreadCountResponse](../../../src/main/java/team/sprintory_backend/notification/dto/UnreadCountResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [NotificationService.readAll](../../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java#L166).

## Operation 6

**GET `/api/v1/notification-preferences`** — Get my notification preferences.

Handler: [NotificationPreferenceController.get](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationPreferenceController.java#L27). Return declaration: `NotificationPreferencesResponse` — [NotificationPreferencesResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationPreferencesResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

Direct domain delegate(s): [NotificationPreferenceService.get](../../../src/main/java/team/sprintory_backend/notification/services/NotificationPreferenceService.java#L46).

## Operation 7

**PUT `/api/v1/notification-preferences`** — Change my notification preferences.

Handler: [NotificationPreferenceController.update](../../../src/main/java/team/sprintory_backend/notification/controllers/NotificationPreferenceController.java#L34). Return declaration: `NotificationPreferencesResponse` — [NotificationPreferencesResponse](../../../src/main/java/team/sprintory_backend/notification/dto/NotificationPreferencesResponse.java#L6). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `UpdateNotificationPreferencesRequest` — [UpdateNotificationPreferencesRequest](../../../src/main/java/team/sprintory_backend/notification/dto/UpdateNotificationPreferencesRequest.java#L13) `@Valid @RequestBody` |

Direct domain delegate(s): [NotificationPreferenceService.update](../../../src/main/java/team/sprintory_backend/notification/services/NotificationPreferenceService.java#L71).

## Operation 8

**GET `/api/v1/projects/{projectId}/tasks/{taskId}/watch`** — Check whether I watch a task.

Handler: [TaskWatchController.get](../../../src/main/java/team/sprintory_backend/notification/controllers/TaskWatchController.java#L26). Return declaration: `WatchResponse` — [WatchResponse](../../../src/main/java/team/sprintory_backend/notification/dto/WatchResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskWatcherService.isWatching](../../../src/main/java/team/sprintory_backend/notification/services/TaskWatcherService.java#L31).

## Operation 9

**PUT `/api/v1/projects/{projectId}/tasks/{taskId}/watch`** — Watch a task.

Handler: [TaskWatchController.watch](../../../src/main/java/team/sprintory_backend/notification/controllers/TaskWatchController.java#L33). Return declaration: `WatchResponse` — [WatchResponse](../../../src/main/java/team/sprintory_backend/notification/dto/WatchResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskWatcherService.watch](../../../src/main/java/team/sprintory_backend/notification/services/TaskWatcherService.java#L38).

## Operation 10

**DELETE `/api/v1/projects/{projectId}/tasks/{taskId}/watch`** — Stop watching a task.

Handler: [TaskWatchController.unwatch](../../../src/main/java/team/sprintory_backend/notification/controllers/TaskWatchController.java#L40). Return declaration: `WatchResponse` — [WatchResponse](../../../src/main/java/team/sprintory_backend/notification/dto/WatchResponse.java#L4). Success status: 200 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `projectId` | `Long` `@PathVariable` |
| `taskId` | `Long` `@PathVariable` |

Direct domain delegate(s): [TaskWatcherService.unwatch](../../../src/main/java/team/sprintory_backend/notification/services/TaskWatcherService.java#L46).
