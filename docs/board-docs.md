# Boards

## Overview

The board shows the project's work as cards in columns, from "to do" on the left to "done" on the right. Moving a card to another column changes the task's status.

Every project has exactly one board, created together with the project. The team can change its columns to match the way it works.

Kanban boards can also limit how many tasks should be in a column at the same time. This is called a work-in-progress (WIP) limit, and it helps the team finish work before starting more.

## Who can do what

| Action | Who |
| --- | --- |
| See the board | Every project member |
| Move tasks | Every project member except Viewers |
| Add, rename, reorder and delete columns, and set WIP limits | Project Manager or workspace admin |

A workspace admin who is not a project member can see and change the columns, but can't see or move the tasks in them.

## How it works

### Starting columns

| Project type | Columns of a new board |
| --- | --- |
| Scrum | To Do, In Progress, In Review, Done |
| Kanban | Backlog, To Do, In Progress, Done |

A Scrum board shows the tasks of the active sprint. A Kanban board shows all tasks.

### Column categories

Each column belongs to a category: `TODO`, `IN_PROGRESS` or `DONE`. The category, and not the name, tells the system what the column means. A team can call its last column "Released", and tasks in it still count as finished if the category is `DONE`.

Reports, sprints, milestones and dependencies all use the category to decide whether a task is finished.

### WIP limits

A limit is a warning, not a wall. If a move puts a fourth task into a column with a limit of 3, the move succeeds, the response contains a warning, and the board marks the column until it is back within its limit.

### Deleting a column

An empty column can simply be deleted. If it still holds tasks, the person chooses another column and the tasks move there. Each move is recorded in the task's history.

If the chosen column is a Done column and some of the moved tasks have open subtasks, the system asks for confirmation first.

### Live updates

Open boards refresh when someone else changes the project's work. See [Live updates](realtime-work-docs.md).

## Rules and limits

- A board has from 2 to 10 columns.
- At least one `TODO` and one `DONE` column must remain.
- Column names have up to 100 characters and must be different from each other, ignoring upper and lower case.
- The Kanban Backlog column always stays first, keeps the category `TODO` and can't be deleted.
- WIP limits exist only in Kanban projects, and not on the Backlog or on Done columns.
- Only top-level tasks count towards a limit; subtasks don't.
- A deleted column can't be restored.
- In a completed or archived project, or an archived workspace, the board can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/board` | Read the columns with their task counts and limits |
| `POST /api/v1/projects/{projectId}/board/columns` | Add a column |
| `PATCH /api/v1/projects/{projectId}/board/columns/{columnId}` | Rename a column, change its category or set its limit |
| `PUT /api/v1/projects/{projectId}/board/columns/order` | Reorder the columns |
| `DELETE /api/v1/projects/{projectId}/board/columns/{columnId}` | Delete a column |

The board endpoint returns the columns only. The cards come from the [task list](tasks-docs.md#main-endpoints) with `order=board`; a Scrum board also sends the `sprintId` of the active sprint.

Example: delete a column and move its tasks to column 2.

```http
DELETE /api/v1/projects/15/board/columns/5
Content-Type: application/json

{
  "targetColumnId": 2
}
```

All board endpoints and fields are in the [board reference](reference/api/board-columns.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example a limit of 0. |
| 400 | `BAD_REQUEST` | The change breaks a board rule, for example a duplicate name, an 11th column, or deleting the last Done column. The message says which one. |
| 403 | `ACCESS_DENIED` | The person's role does not allow changing the board. |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or the person can't see it. |
| 409 | `OPEN_SUBTASKS_CONFIRMATION_REQUIRED` | Tasks with open subtasks would move to a Done column. Send the request again with `"confirmOpenSubtasks": true`. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [ProjectBoardService](../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java) contains all column rules.
- **Project types:** the starting columns and the available features come from one class per project type in the [strategy package](../src/main/java/team/sprintory_backend/project/strategy/ProjectBoardStrategies.java). A new project type needs a new class there.
- **Finished work:** check for the category `DONE`, never for a column name or the last position.
- **Counts:** `taskCount` covers the whole project. A Scrum board should show `sprintTaskCount`, which covers only the active sprint.
- **Deleted columns** stay in the database, hidden from normal queries. Column IDs never change, so tasks and reports can rely on them.
- **Fields:** see the [project DTOs](reference/dto/project.md).

**Related guides:** [Projects](projects-docs.md) · [Tasks](tasks-docs.md) · [Sprints](sprints-docs.md) · [Live updates](realtime-work-docs.md)
