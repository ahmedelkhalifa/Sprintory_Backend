# Email delivery and link configuration

Mail delivery uses Spring Mail SMTP. Auth/invitation flows create purpose-bound links to the configured frontend origin/path; registration failures are surfaced safely, forgot-password failures must not reveal account existence. The notification mail outbox is durable and drained independently (fixed delay in the runtime reference), ensuring slow/unavailable SMTP does not fail a task update. Email subject/body creation uses the existing sanitized notification projection. Avoid secret tokens in logs/audit; one-time links belong only in the intended email.

Local default SMTP is Mailpit port 1025 with inbox UI port 8025. Production needs a real SMTP transport and valid MAIL_FROM, authentication and TLS settings. Configure connection/read/write timeouts (configured 5 seconds). Check mailbox acceptance and recipient delivery separately; a successful SMTP handoff is not proof a person read a message. Retry/outbox state and 90-day retention are configured separately from link expiry.

## Implementation reference

- REST: [Authentication](reference/api/authentication.md), [Notifications](reference/api/notifications.md).
- [security DTOs and enums](reference/dto/security.md).
- [notification DTOs and enums](reference/dto/notification.md).
- [DefaultEmailService](../src/main/java/team/sprintory_backend/notification/email/DefaultEmailService.java).
- [EmailOutboxService](../src/main/java/team/sprintory_backend/notification/services/EmailOutboxService.java).
- [EmailOutboxWorker](../src/main/java/team/sprintory_backend/notification/services/EmailOutboxWorker.java).
- [NotificationEmails](../src/main/java/team/sprintory_backend/notification/services/NotificationEmails.java).
- Related: [auth-endpoints](auth-endpoints.md), [notifications-docs](notifications-docs.md), [deployment](deployment.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
