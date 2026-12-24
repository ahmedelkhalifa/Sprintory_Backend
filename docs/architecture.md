# Architecture

## Overview

Sprintory's backend is one Spring Boot application with a PostgreSQL database. The frontend is a separate application that runs in the browser and talks to the backend over HTTP. This page shows how the parts fit together and which rules every feature follows.

| Part | Technology |
| --- | --- |
| Language and framework | Java 17, Spring Boot 4.1.1, Spring Security 7 |
| Database | PostgreSQL 16, with Flyway for schema changes and Spring Data JPA for access |
| Live updates | Server-Sent Events (SSE), and WebSocket with STOMP for the chat |
| Files | Local folder or a private Amazon S3 bucket |
| Assistant | Spring AI 2.0 with a configurable model provider |
| Build and tests | Maven, JUnit, Mockito, Testcontainers |

## The parts and how they connect

```mermaid
flowchart LR
  UI[Browser frontend] -->|REST and SSE| Controllers
  UI -->|WebSocket| Chat[Chat sockets]
  Controllers --> Services
  Chat --> Services
  Services --> Access[Access checks]
  Services --> DB[(PostgreSQL)]
  Services --> Storage[Local files or S3]
  Services --> Events[Events and queues]
  Events --> Workers[Background workers]
  Workers --> External[Email and Slack]
  GitHub -->|Webhook| Controllers
  Controllers --> Assistant
  Assistant -->|Tools, as the user| Services
  Assistant --> Model[AI model]
```

A normal request goes through these steps:

1. The security filter reads the login cookie and finds the user.
2. The **controller** checks the shape of the request and passes it on.
3. The **service** checks whether the user may do this, applies the rules and saves the change in one transaction.
4. The **repository** reads and writes the database.
5. The answer is turned into a response object. Database objects are never returned directly.
6. After the transaction is saved, live updates are sent and queued emails go out.

## How the code is organised

All code is in `src/main/java/team/sprintory_backend`. There is one package for each feature, such as `task`, `sprint` or `milestone`, and most have the same folders inside:

| Folder | Contains |
| --- | --- |
| `controllers` | The endpoints |
| `dto` | The request and response objects |
| `services` | The rules, access checks and transactions |
| `repositories` | The database queries |
| `models` | The database entities and enums |
| `exceptions` | The errors of this feature |

Some packages are shared by all features:

| Package | Contains |
| --- | --- |
| `common` | Small helpers, such as paging and formatted text |
| `config` | Application setup, including the API documentation |
| `security` | Login, tokens and cookies |
| `exceptionHandler` | Turns errors into the standard error response |
| `audit` | The audit log, and who created or changed a row |

Calculations such as the burndown, project health or the assistant's scores are in classes that don't use the database. They get all data as input, which makes them easy to test and lets several features share one result.

The [source and test map](reference/implementation.md) lists the classes of every package.

## Access control

Access is checked in the services, never only in the frontend.

- [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java) checks everything at workspace level.
- [ProjectAccess](../src/main/java/team/sprintory_backend/project/services/ProjectAccess.java) checks everything inside a project. It asks for a permission, such as "edit tasks", and not for a role name.
- Something you can't see answers 404, exactly like something that does not exist. This way nobody can find out which projects exist.
- Search, reports, exports and the assistant follow the same rules.

See [roles and access](roles-docs.md) and [authentication](auth-endpoints.md).

## Keeping data correct

**Transactions.** A change, its history entry, its audit entry and its queued notifications are saved together or not at all.

**Locks.** When two people change the same project at once, some changes must wait for each other. These locks are always taken in the same order, so that two requests can't block each other forever:

| Change | Lock order |
| --- | --- |
| Tasks, sprints, milestones, boards, allocations | Project |
| Time entries | Project, then the person's time in this workspace |
| Retrospectives | Project, then retrospective |
| Assistant proposals | Project, then proposal |
| Deleting an assistant conversation | Project, then conversation, then its proposals |

**Database rules.** Unique indexes, foreign keys and value checks in the database are the last safeguard if two requests arrive at the same moment.

**Reports** read everything from one consistent snapshot, so the numbers on a page always match each other.

**Deleted items.** Tasks, milestones and many other items are only marked as deleted. Normal queries hide them automatically, but handwritten SQL must filter them itself.

**Schema changes** are numbered SQL files that Flyway runs at startup. See the [migration list](reference/database.md).

## Events, queues and live updates

Slow or unreliable work never happens inside a user's request:

| Work | How it is done |
| --- | --- |
| Notification emails | Saved in a queue with the change, then sent by a worker that tries again after errors |
| Slack messages and files | Saved in their own queues, sent the same way |
| GitHub events | The signature is checked, the event is stored, and a worker processes it |
| Handover packages | Created by a background job |
| Notification bell and board updates | Sent over SSE after the change is saved |
| Chat messages | Sent over WebSocket after the change is saved |

If Slack or the mail server is down, normal work continues. The exceptions are emails for verifying an address, resetting a password and inviting someone. They are sent immediately, because the person is waiting for them.

After a lost connection, clients reconnect and load the current state again. Missed live updates are not repeated. See the [list of jobs and events](reference/runtime.md).

## Security

- Login uses short-lived tokens in cookies that JavaScript can't read. Other tokens, for example for the chat socket, can't be used to log in.
- Only the configured frontend address may call the API from a browser.
- There is no separate CSRF token. The cookies use `SameSite=Lax` instead, so the frontend and the API must be on the same site.
- Secrets come from the environment and are never stored in the code.
- Files are never public. Every download goes through an access check, also when the files are in S3.
- Uploaded files are recognised by their content, not by their name.
- Text from tasks and from the AI model is treated as data, never as instructions or code.

## Limits of the current setup

- The system is designed for **one running backend**. Chat updates, the notification bell and some request limits live in memory and are not shared between several copies.
- Queued work survives a restart. In rare cases an email or Slack message can be sent twice.
- There are no automatic backups. They must be set up on the server, see [deployment](deployment.md).
- Converting large images needs memory, so only two are converted at the same time.

**Related guides:** [API conventions](api-conventions.md) · [Roles and access](roles-docs.md) · [Local development](development.md) · [File storage and S3](s3-storage-docs.md) · [Deployment](deployment.md)
