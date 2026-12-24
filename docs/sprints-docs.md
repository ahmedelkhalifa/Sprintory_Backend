# Sprints

## Overview

A sprint is a fixed period, usually two weeks, in which a Scrum team works on a chosen set of tasks towards one goal. The team plans the sprint, starts it, works through its tasks and then closes it. Unfinished tasks are not lost: they go back to the backlog or into a later sprint.

When a sprint ends, its results are frozen. This keeps the team's reports and velocity correct, even if tasks change later.

Sprints exist only in Scrum projects. Kanban projects don't use them.

## Who can do what

| Action | Who |
| --- | --- |
| See sprints, their tasks and results | Every project member |
| Plan, edit, start and close a sprint | Scrum Master |
| Move tasks into or out of a sprint | Scrum Master |
| Set how many days each person is available | Scrum Master |
| Cancel a sprint | Product Owner or Project Manager |
| Change the project's default sprint length | Project Manager or workspace admin |

## How it works

```mermaid
stateDiagram-v2
  [*] --> Planned: create
  Planned --> Active: start
  Planned --> [*]: delete
  Active --> Completed: close
  Active --> Cancelled: cancel
```

### 1. Plan

The Scrum Master creates a sprint and moves tasks into it from the backlog. If no name or dates are given, the sprint gets a name such as "MOB Sprint 3" and the next free dates, using the project's default length (14 days unless changed). Several sprints can be planned ahead.

**Capacity** is the number of points the team thinks it can finish. The system can suggest one:

> suggested capacity = average velocity × available days ÷ normal days

For example, a team that finishes 30 points on average and has 45 of its usual 50 working days gets a suggestion of 27. The average comes from up to three of the last completed sprints. The suggestion is only advice: planning more than the capacity shows a warning, but it is allowed.

### 2. Start

A sprint can start when it has a goal and at least one task, and no other sprint is active. At this moment the system saves the planned tasks and their points. This is the team's **commitment**, and it does not change afterwards. Tasks added or removed later are recorded as **scope changes**.

### 3. Close

The Scrum Master first sees a preview with the finished and unfinished tasks, and then:

1. says whether the sprint goal was achieved: yes, partially or no
2. chooses where unfinished tasks go: the top of the backlog, a planned sprint or a new sprint
3. confirms, if the sprint is being closed before its end date

Finished tasks stay in the closed sprint. An unfinished task moves as a whole, with its subtasks, and shows how many times it has been carried over.

If an active sprint is past its end date, the Scrum Masters get a reminder every day until it is closed.

### 4. Cancel

If the goal no longer makes sense, the Product Owner or Project Manager can cancel the active sprint and must give a reason. Unfinished tasks go to the top of the backlog. A cancelled sprint does not count towards velocity.

After a sprint is closed or cancelled, the team can hold a [retrospective](retrospectives-docs.md).

## Rules and limits

- Only one sprint per project can be active at a time.
- A sprint lasts from 2 to 90 days, and sprints in the same project can't overlap. If a sprint is closed or cancelled, the next one can start on that same day.
- Only a planned sprint can be deleted. Its tasks return to the backlog.
- A task counts as finished when it is in a column of the Done category. A half-finished task counts as unfinished, with no partial points.
- Subtasks always follow their parent task and can't be planned separately.
- An ended sprint can't be changed. The tasks it keeps, and their subtasks, can't be edited, moved or deleted either. Comments, attachments and time logging still work.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/sprints` | List the planned and active sprints |
| `GET /api/v1/projects/{projectId}/sprints/history` | List the ended sprints, newest first |
| `POST /api/v1/projects/{projectId}/sprints` | Create a sprint |
| `POST /api/v1/projects/{projectId}/sprints/move` | Move a task into, within or out of a sprint |
| `POST /api/v1/sprints/{sprintId}/start` | Start a sprint |
| `GET /api/v1/sprints/{sprintId}/close-preview` | See what closing would do |
| `POST /api/v1/sprints/{sprintId}/complete` | Close the active sprint |
| `POST /api/v1/sprints/{sprintId}/cancel` | Cancel the active sprint |

Example: close a sprint and move its unfinished tasks to sprint 43.

```http
POST /api/v1/sprints/42/complete
Content-Type: application/json

{
  "goalAchieved": "PARTIALLY",
  "goalNote": "Search is ready, filters are not.",
  "carryOverSprintId": 43
}
```

Leave out `carryOverSprintId` to send the tasks to the backlog, or send `"createSprint": true` to put them in a new sprint.

All sprint endpoints and fields are in the [sprints reference](reference/api/sprints.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The request breaks a planning rule, for example a missing goal, no tasks, or dates that overlap another sprint. The message says which one. |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid. |
| 403 | `ACCESS_DENIED` | The person is a project member, but their role does not allow this action. |
| 404 | `RESOURCE_NOT_FOUND` | The sprint does not exist, or the person can't see its project. |
| 409 | `SPRINT_ALREADY_ACTIVE` | Another sprint is already active. |
| 409 | `EARLY_CLOSE_CONFIRMATION_REQUIRED` | The end date has not been reached. Ask the person, then send the request again with `"confirmEarlyClose": true`. |
| 409 | `CONFLICT` | The sprint is in the wrong state for this action, for example already ended, or the project is completed or archived. |

## For developers

- **Where the rules are:** [SprintService](../src/main/java/team/sprintory_backend/sprint/services/SprintService.java) contains every sprint rule. The capacity formula is in [SprintCapacityCalculator](../src/main/java/team/sprintory_backend/sprint/services/SprintCapacityCalculator.java).
- **Locking:** every change checks the permission, locks the project row and only then loads the sprint. Two people can therefore not start two sprints at once; a unique index in the database is a second safeguard.
- **Closing and cancelling** each run in one transaction. If any part fails, the sprint stays active. The final daily snapshot is saved before unfinished tasks leave the sprint, because the burndown needs them.
- **Checking for an ended sprint:** use `SprintStatus.isEnded()`, which covers both completed and cancelled sprints. New code that edits, moves or deletes tasks must call `TaskApiService.requireOpenSprint`.
- **Scope changes** after the start go through [SprintScopeHistoryWriter](../src/main/java/team/sprintory_backend/sprint/services/SprintScopeHistoryWriter.java), which feeds the burndown and the task history.
- **Fields:** see the [sprint DTOs](reference/dto/sprint.md).

**Related guides:** [Burndown and velocity](burndown-docs.md) · [Retrospectives](retrospectives-docs.md) · [Tasks](tasks-docs.md) · [Boards](board-docs.md) · [Reports](reports-docs.md)
