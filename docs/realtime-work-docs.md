# Live board and backlog updates

## Overview

When several people look at the same board, everyone should see a moved card without refreshing the page. Sprintory does this with a small live stream for each project: when work in the project changes, the server tells every open page to reload its data.

The stream sends only the message "something changed", not the change itself. The page then loads the board or backlog in the normal way, so the usual permissions always apply.

## Who can do what

| Action | Who |
| --- | --- |
| Open the live stream of a project | Every project member |

A workspace admin who is not in the project cannot open it.

## How it works

```mermaid
sequenceDiagram
    participant A as Ada's browser
    participant S as Server
    participant G as Grace's browser
    G->>S: Open the work stream
    A->>S: Move a task
    S-->>A: Saved
    S-->>G: work-changed
    G->>S: Load the board again
```

1. The page opens the stream with the browser's `EventSource`. This uses Server-Sent Events: one long HTTP response that the server keeps adding to.
2. After every successful connection, the page loads the board once, because changes made while it was disconnected are not repeated.
3. When `work-changed` arrives, the page loads the data it shows again.
4. When `access-revoked` arrives, the person has lost access. The page closes the stream and removes the project's data.

| Event | Meaning |
| --- | --- |
| `work-changed` | Work in this project changed. The content is empty; load the data again |
| `access-revoked` | You can no longer see this project. Close the stream |

A change is announced only after it has been saved. A request that failed never causes an update.

## Rules and limits

- A stream closes after 10 minutes. The browser reconnects by itself after about 3 seconds.
- A keep-alive message is sent every 25 seconds, and access is checked again each time.
- One person can have 5 streams open. Opening another one closes the oldest.
- One backend instance accepts 200 streams.
- Events are hints, not a log. They can be combined, and missed ones are not sent again.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/work-stream` | Open the live stream (`text/event-stream`) |

Example: what the client receives after a change.

```text
event: work-changed
data: {}
```

The endpoint is described with the [board reference](reference/api/board-columns.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 401 | `AUTHENTICATION_ERROR` | You are not signed in, or your sign-in has expired. Refresh it, then connect again |
| 403 | `ACCESS_DENIED` | You are a workspace admin but not a member of the project |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or you cannot see it |

## For developers

- **How a change is noticed:** database triggers on the work tables send a PostgreSQL `NOTIFY`. PostgreSQL delivers it only after a commit, and to every backend instance. Services therefore don't publish anything for the live board.
- **Classes:** [ProjectWorkListener](../src/main/java/team/sprintory_backend/project/live/ProjectWorkListener.java) receives the database messages, [ProjectWorkStreams](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreams.java) keeps the open streams, and [ProjectWorkStreamAccess](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamAccess.java) checks access. The endpoint is in [ProjectWorkStreamController](../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamController.java).
- **Database connection:** the listener keeps one connection for itself in each instance. Count it when you choose the size of the connection pool.
- **If the listener fails,** all streams are closed. Clients reconnect and reload, so they never show old data without knowing it.
- **Behind a proxy,** response buffering must be off for this path, and the read timeout must be longer than the keep-alive interval.
- **Three live channels:** this stream, the [notification bell](notifications-docs.md) and the [chat](project-chat-docs.md) are separate connections with separate rules.

**Related guides:** [Boards](board-docs.md) · [Project chat](project-chat-docs.md) · [Notifications](notifications-docs.md) · [Deployment](deployment.md)
