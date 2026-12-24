# Notifications

## Overview

Notifications tell people about things that concern them: a task was assigned to them, someone mentioned them, or a sprint started. They appear at the bell in the application, and some are also sent by email.

Each person chooses which kinds of notifications they want and how they receive them. People can also watch a task to follow it, even when it is not assigned to them.

## Who can do what

| Action | Who |
| --- | --- |
| Read, open and mark notifications as read | Everyone, only their own |
| Change notification preferences | Everyone, only their own |
| Watch or stop watching a task | Every project member, including Viewers |

## How it works

### Who is told

People are not told about their own actions, and only current project members receive notifications about a project. One event creates at most one notification per person.

**Tasks**

| Type | When | Who is told |
| --- | --- | --- |
| `TASK_ASSIGNED` | A task is assigned | The newly assigned people |
| `TASK_STATUS_CHANGED` | A task moves to another column | Its watchers |
| `TASK_UNBLOCKED` | The last open blocker of a task is done | Its assignees, even if they finished the blocker themselves |
| `GITHUB_MOVE_SKIPPED` | A merged pull request could not move the task to Done | Its watchers |
| `TASK_COMMENTED` | A comment is added | Its watchers, except those mentioned in the comment |
| `MENTIONED` | Someone is mentioned in a task, comment, chat message or retrospective card | The mentioned people |

**Projects and allocations**

| Type | When | Who is told |
| --- | --- | --- |
| `PROJECT_MEMBER_ADDED` | Someone is added to a project | That person |
| `PROJECT_ROLES_CHANGED` | Someone's project roles change | That person |
| `PROJECT_LIFECYCLE_CHANGED` | A project is completed, reopened, archived or restored | Every other project member |
| `PROJECT_HANDOVER_READY`, `PROJECT_HANDOVER_FAILED` | A handover package is finished or failed | The person who requested it |
| `ALLOCATION_ADDED`, `ALLOCATION_CHANGED`, `ALLOCATION_REMOVED` | Someone's allocation changes | That person |
| `SLACK_NEEDS_RECONNECTING`, `SLACK_FILE_SYNC_NEEDS_ATTENTION` | A Slack connection stops working | The Project Managers, once per problem |

**Sprints and retrospectives**

| Type | When | Who is told |
| --- | --- | --- |
| `SPRINT_STARTED`, `SPRINT_COMPLETED`, `SPRINT_CANCELLED` | The state of a sprint changes | Every other project member |
| `SPRINT_OVERDUE` | The active sprint is past its end date; checked every day at 09:00 UTC | The Scrum Masters |
| `RETRO_REMINDER` | A sprint has ended and needs a retrospective | The other Scrum Masters, Product Owners and Project Managers |
| `RETRO_OPENED`, `RETRO_CLOSED` | A retrospective is opened or closed | Every other project member |

**Account**

| Type | When | Who is told |
| --- | --- | --- |
| `WORKSPACE_INVITATION` | Someone is invited to a workspace | The invited person, if they already have an account |
| `PASSWORD_RESET` | A password was reset | The owner of the account |
| `LOGIN_FAILED_REPEATED` | 5 wrong passwords within 15 minutes | The owner of the account |

### Preferences

Preferences are set for each category and apply to all workspaces.

| Category | Bell | Email | Can be changed |
| --- | --- | --- | --- |
| `ASSIGNMENT` | On | On | Yes |
| `MENTION` | On | On | Yes |
| `COMMENT` | On | Off | Yes |
| `STATUS_CHANGE` | On | Off | Yes |
| `PROJECT_MEMBERSHIP` | On | Off | Yes |
| `SPRINT` | On | Off | Yes |
| `INVITATION` | On | On | No |
| `SECURITY` | On | On | No |

Project, allocation and Slack notifications belong to `PROJECT_MEMBERSHIP`, and retrospective notifications to `SPRINT`. Changes to a project's state, finished handover packages and Slack problems always appear at the bell; for these, the preference controls only the email.

### Watching a task

You start watching a task automatically when you create it, are assigned to it or comment on it. You can stop at any time. Leaving the project removes your watches.

### Opening a notification

Opening a notification marks it as read and tells the client where to go: to a task, a sprint, a project or a chat message. Access is checked again at that moment. If you can no longer see the target, the answer is `404`, but the notification still counts as read.

### The live bell

The bell uses a live stream (Server-Sent Events). It sends the new number of unread notifications and each new notification. As with the [live board](realtime-work-docs.md), a stream closes after 10 minutes, the browser reconnects, and missed events are not repeated. Load the list again after connecting.

## Rules and limits

- Notifications are kept for 90 days.
- A person can have 5 bell streams open. Opening another one closes the oldest.
- Notifications never contain a full comment, only a short excerpt of up to 200 characters.
- When an action fails, no notification is created.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/notifications` | List your notifications; filter with `unreadOnly` and `workspaceId` |
| `GET /api/v1/notifications/unread-count` | Number of unread notifications |
| `POST /api/v1/notifications/{id}/open` | Mark as read and get the target |
| `POST /api/v1/notifications/read-all` | Mark all as read |
| `GET /api/v1/notifications/stream` | Open the live stream |
| `GET /api/v1/notification-preferences` | Read your preferences |
| `PUT /api/v1/notification-preferences` | Change your preferences |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}/watch` | See whether you watch a task |
| `PUT /api/v1/projects/{projectId}/tasks/{taskId}/watch` | Start watching a task |
| `DELETE /api/v1/projects/{projectId}/tasks/{taskId}/watch` | Stop watching a task |

Example: get comments by email too. Categories that are not sent stay unchanged.

```http
PUT /api/v1/notification-preferences
Content-Type: application/json

{
  "preferences": [
    { "category": "COMMENT", "inApp": true, "email": true }
  ]
}
```

All notification endpoints and fields are in the [notifications reference](reference/api/notifications.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A category that is always on was turned off |
| 401 | `AUTHENTICATION_ERROR` | Your sign-in has expired. Refresh it before reopening the stream |
| 404 | `RESOURCE_NOT_FOUND` | The notification does not exist or is not yours, or its target is gone or no longer visible to you |

## For developers

- **How it is built:** a feature publishes an event such as `TaskAssigned` inside its transaction. [NotificationListener](../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java) decides who is told and applies the preferences. The feature never chooses the recipients.
- **Transactions:** [NotificationService](../src/main/java/team/sprintory_backend/notification/services/NotificationService.java) writes the notification in the same transaction as the action. [NotificationStreamService](../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java) sends it to the bell only after the commit.
- **The stream request must not use the database.** It stays open for minutes and would hold a database connection for all that time.
- **Removing people:** code that takes someone out of a project or workspace must also delete their task watches.
- **A new type** needs a value in `NotificationType`, a migration for the check constraint, a text and an email subject. Defaults are in `NotificationCategory`.
- **Email** is described in [Email delivery](email-service.md). **Fields:** see the [notification DTOs](reference/dto/notification.md).

**Related guides:** [Email delivery](email-service.md) · [Rich text and mentions](mentions-docs.md) · [Project chat](project-chat-docs.md) · [Slack](slack-docs.md)
