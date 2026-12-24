# Task dependencies

## Overview

A dependency says that one task must be finished before another can go on. If "Build the API" blocks "Connect the screen", the second task is shown as blocked until the first one is done.

This helps the team work in the right order and see what is holding things up. A dependency gives a warning but does not forbid anything: people can still move a blocked task if they confirm it.

## Who can do what

| Action | Who |
| --- | --- |
| See dependencies | Every project member |
| Add and remove dependencies | Every project member except Viewers |

A workspace admin who is not a member of the project can't see its dependencies.

## How it works

### One link, two views

A dependency is one link with a direction. It is visible on both tasks: "Blocks" on the first and "Blocked by" on the second. It has to be added only once, from either task.

### When a task is blocked

A task is blocked while at least one task that directly blocks it is not in a Done column. Deleted tasks don't block anything.

The system works this out each time. When the last blocker is finished, deleted or unlinked, the task is no longer blocked and its assignees get a notification.

### Moving a blocked task

Moving a blocked task forward, for example from "To Do" to "In Progress", asks for confirmation. The system answers with status 409 and the list of open blockers. If the person wants to continue, the request is sent again with `"confirmBlocked": true`.

Moving a task back, or within the same category, never asks.

### No circles

Tasks can't block each other in a circle, because then none of them could ever start. The system refuses such a link, also when the circle goes through several tasks, and shows the full path:

```mermaid
flowchart LR
  A[MOB-10] -->|blocks| B[MOB-11]
  B -->|blocks| C[MOB-12]
  C -.->|refused| A
```

## Rules and limits

- Both tasks must be in the same project.
- Only top-level tasks can have dependencies; subtasks can't.
- A task can't block itself, and the same link can't exist twice.
- Links of a deleted task are hidden but kept. They count when the system looks for circles, and they work again after the task is restored.
- A [GitHub](integrations-docs.md) pull request does not move a blocked task to Done automatically, because nobody is there to confirm it.
- In a completed or archived project, or an archived workspace, dependencies can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/tasks/{id}/dependencies` | List what blocks a task and what it blocks |
| `POST /api/v1/tasks/{id}/dependencies` | Add a dependency |
| `DELETE /api/v1/dependencies/{id}` | Remove a dependency |

Example: task 10 blocks task 11.

```http
POST /api/v1/tasks/11/dependencies
Content-Type: application/json

{
  "blockerId": 10,
  "blockedId": 11
}
```

The task in the path must be one of the two. Every task response also contains `blocked` and `openBlockers`, and the task list accepts `blockedOnly=true`.

All dependency endpoints and fields are in the [dependencies reference](reference/api/dependencies.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | One of the two task IDs is missing or not valid. |
| 400 | `BAD_REQUEST` | The link is not possible, for example a task blocking itself, a subtask, or a task of another project. |
| 403 | `ACCESS_DENIED` | Viewers can't change dependencies. |
| 404 | `RESOURCE_NOT_FOUND` | The task or link does not exist, or the person is not in the project. |
| 409 | `DEPENDENCY_ALREADY_EXISTS` | The two tasks are already linked in this direction. |
| 409 | `DEPENDENCY_CYCLE` | The link would create a circle. `cyclePath` lists the task keys. |
| 409 | `BLOCKED_TASK_CONFIRMATION_REQUIRED` | A blocked task is being moved forward. Confirm to continue. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [DependencyService](../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java) adds and removes links. [DependencyGraph](../src/main/java/team/sprintory_backend/dependency/services/DependencyGraph.java) looks for circles and does not use the database.
- **Blocked state:** [BlockedStateService](../src/main/java/team/sprintory_backend/dependency/services/BlockedStateService.java) finds open blockers for a page of tasks in one query. Don't use it for a whole large project: the query becomes slow with many task IDs.
- **Notifications:** code that can finish, delete or unlink a blocker compares the blocked tasks before and after with [UnblockedTracker](../src/main/java/team/sprintory_backend/dependency/services/UnblockedTracker.java).
- **Locking:** links are added and removed under the project row lock. Without it, two people could create the two halves of a circle at the same moment.
- **Fields:** see the [dependency DTOs](reference/dto/dependency.md).

**Related guides:** [Tasks](tasks-docs.md) · [Timeline](schedule-docs.md) · [Boards](board-docs.md) · [Assistant](ai-docs.md)
