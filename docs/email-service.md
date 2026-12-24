# Email delivery

## Overview

Sprintory sends two kinds of email. Account emails contain a link that a person needs right now, for example to verify an address or reset a password. Notification emails tell people about their work and can arrive a little later.

The two kinds are sent differently. An account email is sent while the request is running, so a problem is noticed at once. A notification email is first saved in the database and sent in the background, so a slow mail server never slows down or breaks work on a task.

There are no email endpoints. Emails are always a result of another action.

## How it works

### Account emails

| Email | Sent when | If sending fails |
| --- | --- | --- |
| Verify your address | Someone registers | The registration is undone and answers `503` |
| Workspace invitation | An admin invites someone | The invitation request answers `503` |
| Reset your password | Someone asks for a new password | The answer stays the same and the problem is only logged |

The password reset does not report a failure, because an error only for registered addresses would reveal which addresses have an account.

### Notification emails

1. An action, for example assigning a task, saves the email in a waiting list (the *outbox*) together with the action itself. If the action fails, the email disappears with it.
2. A background job checks the outbox every 15 seconds and sends what is waiting.
3. If sending fails, the job tries again after 1 minute, 5 minutes, 15 minutes, 1 hour and 6 hours.
4. After the last attempt the email is marked as failed and is not tried again.

Which notifications are also sent by email depends on each person's [preferences](notifications-docs.md#preferences).

### Links

Links in emails open the web application, not this API. They are built from the address of the frontend and a path for each kind of page, such as a task, a project or a chat message.

### Trying it locally

Local development uses [Mailpit](https://mailpit.axllent.org/), a small mail server that catches every email instead of delivering it.

```bash
docker run -p 1025:1025 -p 8025:8025 axllent/mailpit
```

The emails then appear at `http://localhost:8025`. Without Mailpit the application starts normally, but registration answers `503`.

## Rules and limits

- Emails are written in English and are sent as HTML with a plain text version.
- Connecting to, reading from and writing to the mail server each time out after 5 seconds.
- Notification emails contain only a short excerpt of a comment, never the full text.
- Finished entries in the outbox are deleted after 90 days.
- A successful send means that the mail server accepted the email. It does not prove that the email arrived.

## Configuration

| Variable | Meaning | Default |
| --- | --- | --- |
| `MAIL_HOST`, `MAIL_PORT` | Address of the mail server | `localhost`, `1025` |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Sign-in for the mail server | empty |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | Turn on sign-in and encryption | `false` |
| `MAIL_FROM` | Sender address | `no-reply@sprintory.local` |

A real mail server normally needs both sign-in and encryption, and a sender address that it accepts. All settings are in the [configuration reference](reference/configuration.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 503 | `SERVICE_UNAVAILABLE` | A verification or invitation email could not be sent. Check the mail settings and try again |

## For developers

- **Account emails:** [DefaultEmailService](../src/main/java/team/sprintory_backend/notification/email/DefaultEmailService.java) sends them during the request.
- **Notification emails:** [NotificationEmails](../src/main/java/team/sprintory_backend/notification/services/NotificationEmails.java) writes the text, [EmailOutboxService](../src/main/java/team/sprintory_backend/notification/services/EmailOutboxService.java) saves it, and [EmailOutboxWorker](../src/main/java/team/sprintory_backend/notification/services/EmailOutboxWorker.java) sends it outside any transaction.
- **For a new notification email,** use the outbox and never send it directly inside an action.
- **Layout:** all emails share `src/main/resources/templates/email/layout.html`.
- **Secrets:** a link with a token belongs only in the email itself. Never write it to a log, a notification or the audit log.

**Related guides:** [Notifications](notifications-docs.md) · [Authentication](auth-endpoints.md) · [Workspaces](workspaces-docs.md) · [Deployment](deployment.md)
