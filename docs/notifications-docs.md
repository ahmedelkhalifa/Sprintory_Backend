# Notifications, preferences and live bell

Notifications are recipient-scoped persisted rows plus optional email outbox records. Domain producers publish events within the action transaction; NotificationListener resolves recipients from current project members, task watchers and mention targets, excludes the actor for ordinary events, and applies preference categories. Lifecycle/handover and broken-integration notices have their own required behavior. Do not send duplicated notification events when a task creation already includes an assignment. The bell state is independent of chat channel unread.

## API behavior
Get list/unread count, mark read/all read, and open a notification; opening rechecks access to its referenced resource even after membership changes. NotificationTargetResponse may identify TASK, PROJECT, CHAT or other supported target kinds. CHAT includes stable channel/message IDs and deep-links to the message; legacy chat mentions without a stored message ID retain project navigation. A missing target must not reveal private data. The preference API controls channels/categories and task watching is separate per task.

## Live and email delivery
GET /api/v1/notifications/stream uses SSE. Named events notification and unread-count send updates after commit; the initial count is loaded off the long-lived HTTP thread to avoid pinning a connection. Up to five streams/user; heartbeat and ten-minute stream timeout, clients reconnect and refetch. Email outbox is written transactionally and drained by a scheduled worker; failures retry without rolling back domain operations. Do not send SMTP inside the normal task mutation. Nightly retention for notifications and finished mail is 90 days by default. Expiration applies to data retention, not user access.

Inspect NotificationType/category, NotificationMessages and NotificationEmails for exact event text, delivery preferences, target/link mapping. Never include secret payloads, private URLs or credential material. Keep notification and task-history distinctions explicit.

## Implementation reference

- REST: [Notifications](reference/api/notifications.md).
- [notification DTOs and enums](reference/dto/notification.md).
- [NotificationService](../src/main/java/team/sprintory_backend/notification/services/NotificationService.java).
- [NotificationListener](../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java).
- [NotificationStreamService](../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java).
- [NotificationPreferenceService](../src/main/java/team/sprintory_backend/notification/services/NotificationPreferenceService.java).
- [TaskWatcherService](../src/main/java/team/sprintory_backend/notification/services/TaskWatcherService.java).
- [NotificationEmails](../src/main/java/team/sprintory_backend/notification/services/NotificationEmails.java).
- [EmailOutboxWorker](../src/main/java/team/sprintory_backend/notification/services/EmailOutboxWorker.java).
- Related: [email-service](email-service.md), [project-chat-docs](project-chat-docs.md), [realtime-work-docs](realtime-work-docs.md), [slack-docs](slack-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
