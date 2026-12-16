# Sprintory — Progress, Sprint and Workload history reports API contract (R22, PMP-55)

**Status:** contract written before the code (7 Dec 2026) for the frontend (PMP-178, Amir) and for the report exports (PMP-56, Damir). Backend: PMP-177, branch `features/remaining-reports`. Acceptance testing: PMP-179 (Mobeen). See [§11 Implementation status](#11-implementation-status).
**Applies to:** backend `GET /api/v1/projects/{projectId}/reports/progress`, `GET /api/v1/sprints/{sprintId}/report`, `GET /api/v1/projects/{projectId}/reports/workload-history`, the new `overdueOnly` task-list filter, the column `projects.closed_at` (V26), and the sprint history order and paging (PMP-169).
**Related:** [Burndown and velocity](./burndown-docs.md), [Sprints](./sprints-docs.md), [Milestones](./milestones-docs.md), [Schedule](./schedule-docs.md), [Dependencies](./dependencies-docs.md), [Allocations](./allocations-docs.md), [Workload](./workload-docs.md), [Time reporting](./time-reporting-docs.md), [Tasks](./tasks-docs.md), [Project health](./project-health-docs.md) (shares the overdue and conflict counts), [Roles](./roles-docs.md), [API conventions](./api-conventions.md), [Requirements](./requirements.md) R22.

This document is the single reference for the three new reports. The backend implements it, the frontend builds the report pages against it, the exports (PMP-56) reuse the same responses, and acceptance testing checks it. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *"As a project manager, I want reports on progress, sprints, time, and workload, so that I can inform stakeholders and make decisions."*

- The project's **Reports** tab already has Time, Burndown and Velocity. Those three do not change. This story adds three reports:
  1. **Progress:** how far the project (or one sprint or milestone) is, its risks, and a weekly trend.
  2. **Sprint** (Scrum only): how one sprint went: committed, added, removed, completed, carried over.
  3. **Workload history:** who was overloaded in past weeks.
- **Read-only.** Reports only read existing data, are calculated when they are opened, and are never stored.
- **Calculated by the backend.** The frontend only draws what it receives; it never counts tasks or adds up points itself.
- **Projects are private** ([API conventions §5](./api-conventions.md#5-private-projects-and-access-control)). Someone who is not a member of the project gets `404`, as for a missing project.
- **Completed and archived projects** (and archived workspaces) stay readable: all three reports work there.
- **Scrum and Kanban.** The Sprint report and the Progress report's sprint filter exist only in Scrum projects.
- **Not real-time.** Reload the report when the page opens or a filter changes.

### Who can do what

| Action | Not in the project (workspace admins included) | Viewer | Member/Developer | Scrum Master, Product Owner, Project Manager |
| --- | --- | --- | --- | --- |
| Progress report | 404 | allowed | allowed | allowed |
| Sprint report | 404 | allowed | allowed | allowed |
| Workload history | 404 | 403 | own row only | every person |

- No new permission. Progress and Sprint need `VIEW_WORK`. Workload history uses the same rule as the Workload page ([workload-docs.md §1](./workload-docs.md#1-access-and-rules)):
  - `ALLOCATION_VIEW_ALL` (PM, PO, SM) sees everyone
  - `ALLOCATION_VIEW_OWN` (every other role but Viewer) sees only their own row
  - anyone else gets `403`
- A workspace admin who is not a project member gets `404` from all three, as on the Timeline, the Time report and the Workload page. A workspace admin who is a member gets what their project role allows.

---

## 2. Endpoints at a glance

All endpoints need the access-token cookie. Responses are JSON, fields in `camelCase`, dates as `YYYY-MM-DD`, times as ISO-8601 UTC.

| Method | Path | Permission | Success |
| --- | --- | --- | --- |
| `GET` | `/api/v1/projects/{projectId}/reports/progress?from=&to=&sprintId=&milestoneId=` | `VIEW_WORK` | `200 ProgressReportResponse` ([§4](#4-progress-report)) |
| `GET` | `/api/v1/sprints/{sprintId}/report` | `VIEW_WORK` | `200 SprintReportResponse` ([§5](#5-sprint-report)) |
| `GET` | `/api/v1/projects/{projectId}/reports/workload-history?from=&to=` | `ALLOCATION_VIEW_ALL` or `ALLOCATION_VIEW_OWN` | `200 WorkloadHistoryResponse` ([§6](#6-workload-history-report)) |

Two existing endpoints change for these reports:

| Method | Path | Change |
| --- | --- | --- |
| `GET` | `/api/v1/projects/{projectId}/sprints/history?page=&size=` | **Breaking (PMP-169):** newest first, and paginated (`PageResponse<SprintResponse>` instead of an array). See [sprints-docs.md §2](./sprints-docs.md#2-sprint-endpoints). |
| `GET` | `/api/v1/projects/{projectId}/tasks?overdueOnly=true` | New optional filter, so the Progress report's overdue number opens a matching list. See [tasks-docs.md §3.2](./tasks-docs.md#32-list-and-search-a-projects-tasks). |

---

## 3. Rules shared by all reports

1. **Done** means the task is in a column whose category is `DONE`, never a column name ([board-docs.md](./board-docs.md)). `IN_PROGRESS` and `TODO` are the other two categories.
2. **Only top-level tasks count** (stories, tasks, bugs). Subtasks follow their parent and are never counted.
3. **Deleted tasks are not counted.** A restored task counts again. The one exception is the Sprint report's frozen data of an ended sprint ([§5.3](#53-frozen-and-live-data)).
4. **Unestimated tasks** count as 0 story points but are counted in the task counts. Every report that sums points also returns how many tasks have no estimate, for a notice.
5. **Percentages** are whole numbers, **rounded half up**: 20 of 26 points is 77 %.
6. **Points or tasks:** a percentage is measured in story points as soon as any counted task has some. When none has, it is measured in tasks (`percentBasis`). This is the rule of milestone progress.
7. **"Today"** is the server's date, as on the Milestones and Workload pages. It is returned as `today` so the frontend never trusts the browser's clock.
8. **Filters are the current state.** The sprint and milestone filters use the task's current sprint and milestone. A task carried out of a sprint is no longer "in" that sprint; the Sprint report is the place for what a sprint was.
9. **Weeks** run Monday to Sunday.

---

## 4. Progress report

`GET /api/v1/projects/{projectId}/reports/progress?from=2026-11-08&to=2026-12-07&sprintId=42&milestoneId=5`

### 4.1 Query parameters

| Parameter | Values | Default | Invalid |
| --- | --- | --- | --- |
| `from`, `to` | Dates, inclusive. They set **only the trend** ([§4.5](#45-trend)). Give both or neither. | today − 29 days to today (30 days) | `400` "Provide both from and to, or neither." / "'from' must not be after 'to'." / "The date range cannot exceed 366 days." |
| `sprintId` | A sprint of this project, any state (Scrum only) | none: every task | `404` "Sprint not found." (missing, another project's, or a Kanban project) |
| `milestoneId` | A live milestone of this project | none | `404` "Milestone not found." |

`sprintId` and `milestoneId` can be combined: then a task must match both. They narrow the summary, the breakdowns, the risks and the trend. The milestones section is narrowed only by `milestoneId` ([§4.4](#44-milestones-and-risks)).

### 4.2 Example

20 top-level tasks, 50 points. 8 tasks (20 points) are done, 5 tasks (15 points) are in progress, 7 tasks (15 points) are to do. 2 tasks have no estimate.

```json
{
  "today": "2026-12-07",
  "from": "2026-11-08",
  "to": "2026-12-07",
  "sprintId": null,
  "milestoneId": null,
  "summary": {
    "totalTasks": 20, "doneTasks": 8, "inProgressTasks": 5, "todoTasks": 7,
    "totalPoints": 50, "donePoints": 20, "inProgressPoints": 15, "todoPoints": 15,
    "unestimatedTasks": 2,
    "percentBasis": "POINTS",
    "percentComplete": 40
  },
  "byType": [
    { "type": "STORY", "totalTasks": 10, "doneTasks": 4, "totalPoints": 34, "donePoints": 13 },
    { "type": "TASK",  "totalTasks": 6,  "doneTasks": 3, "totalPoints": 12, "donePoints": 6 },
    { "type": "BUG",   "totalTasks": 4,  "doneTasks": 1, "totalPoints": 4,  "donePoints": 1 }
  ],
  "byPriority": [
    { "priority": "HIGH",   "totalTasks": 8,  "doneTasks": 5, "totalPoints": 22, "donePoints": 12 },
    { "priority": "MEDIUM", "totalTasks": 12, "doneTasks": 3, "totalPoints": 28, "donePoints": 8 }
  ],
  "byAssignee": [
    { "userId": 7,    "name": "Damir Gabaidullin", "totalTasks": 9, "doneTasks": 5, "totalPoints": 25, "donePoints": 14 },
    { "userId": 12,   "name": "Mobeen Sidahmed",   "totalTasks": 8, "doneTasks": 3, "totalPoints": 20, "donePoints": 6 },
    { "userId": null, "name": "Unassigned",        "totalTasks": 3, "doneTasks": 0, "totalPoints": 5,  "donePoints": 0 }
  ],
  "milestones": [
    {
      "id": 5, "name": "Beta release", "targetDate": "2026-12-20", "status": "UPCOMING",
      "progress": { "totalTasks": 6, "doneTasks": 2, "totalPoints": 18, "donePoints": 5, "basis": "POINTS", "percent": 27 }
    }
  ],
  "risks": { "overdueTasks": 3, "blockedTasks": 2, "scheduleConflicts": 1 },
  "trend": [
    { "start": "2026-11-08", "end": "2026-11-08", "created": 0, "completed": 1 },
    { "start": "2026-11-09", "end": "2026-11-15", "created": 4, "completed": 2 },
    { "start": "2026-11-16", "end": "2026-11-22", "created": 3, "completed": 1 },
    { "start": "2026-11-23", "end": "2026-11-29", "created": 2, "completed": 3 },
    { "start": "2026-11-30", "end": "2026-12-06", "created": 5, "completed": 1 },
    { "start": "2026-12-07", "end": "2026-12-07", "created": 1, "completed": 0 }
  ]
}
```

20 of 50 points is 40 %, 8 of 20 tasks (AC 7).

### 4.3 Summary and breakdowns

| Field | Meaning |
| --- | --- |
| `today` | The server's date. |
| `from`, `to` | The trend's range actually used (the defaults when none was given). |
| `sprintId`, `milestoneId` | The filters applied, or `null`. |
| `summary.totalTasks`, `doneTasks`, `inProgressTasks`, `todoTasks` | Counts of the selected tasks by column category. `done + inProgress + todo = total`. |
| `summary.totalPoints`, `donePoints`, `inProgressPoints`, `todoPoints` | The same in story points. |
| `summary.unestimatedTasks` | Selected tasks without an estimate. When above 0, show "N tasks have no estimate and count as 0 points". |
| `summary.percentBasis` | `POINTS` when `totalPoints > 0`, else `TASKS` (AC 8). |
| `summary.percentComplete` | `donePoints / totalPoints` or `doneTasks / totalTasks`, rounded. `null` when there are no tasks. |
| `byType` | One row per type that has at least one selected task, in the order `STORY`, `TASK`, `BUG`. |
| `byPriority` | One row per priority that has at least one selected task, in the order `HIGHEST`, `HIGH`, `MEDIUM`, `LOW`, `LOWEST`. |
| `byAssignee` | One row per assignee with at least one selected task, by name (ignoring case). The **Unassigned** row (`userId: null`, `name: "Unassigned"`) comes last and only when it has tasks. A former member who still has tasks keeps their row. |

Every breakdown row has `totalTasks`, `doneTasks`, `totalPoints` and `donePoints`; draw "done versus total" from them (AC 9).

### 4.4 Milestones and risks

**`milestones`**: every live milestone of the project, by target date then name, each as on the Milestones page ([milestones-docs.md §4](./milestones-docs.md)):

| Field | Meaning |
| --- | --- |
| `id`, `name`, `targetDate` | The milestone; link to its page. |
| `status` | `EMPTY`, `UPCOMING`, `OVERDUE` or `REACHED`, calculated the Milestones page's way. |
| `progress` | `MilestoneProgress` as on the Milestones page. |

- The section is **project-wide**, so its numbers always match the Milestones page. Its `percent` is rounded down there (milestones-docs), not half up.
- `sprintId` does **not** narrow it. `milestoneId` narrows it to that one milestone (AC 10, 12).

**`risks`**: three counts over the selected tasks (AC 13):

| Field | Counts | Link |
| --- | --- | --- |
| `overdueTasks` | Tasks with a due date before today that are not done | Task list with `overdueOnly=true` (plus the report's `sprintId` / `milestoneId`) |
| `blockedTasks` | Tasks with at least one live blocker that is not done, the rule of the task list's `blockedOnly=true` ([dependencies-docs.md](./dependencies-docs.md)) | Task list with `blockedOnly=true` (plus the same filters) |
| `scheduleConflicts` | Conflicts of the Timeline ([schedule-docs.md §4](./schedule-docs.md)) that involve at least one selected task. The Timeline's own calculation is used, over the whole project, so a filter never hides a conflict. | The Timeline |

The two task-list links show exactly the counted tasks, because they use the same filters and rules.

### 4.5 Trend

`trend` is one entry per week of `[from, to]`. The first and last weeks are **clipped** to the range, so they can be shorter than seven days (as in the example).

| Field | Meaning |
| --- | --- |
| `start`, `end` | The days of the entry, inclusive. |
| `created` | Selected tasks created on those days. |
| `completed` | Selected tasks **currently done** whose completion date is on those days. |

- **The completion date** of a done task is the time of its **last move into a column**, taken from the task history. A task completed, reopened and completed again is therefore counted once, in the week of its last completion (AC 15). A task that is not done now is never counted as completed.
- A done task with no move in its history (created directly in a done column, or imported from Jira) uses its creation time.
- Column names are not used, so renaming or recategorizing a column does not break the trend.
- Days are the server's dates.

---

## 5. Sprint report

`GET /api/v1/sprints/{sprintId}/report`

Works for any **started** sprint: `ACTIVE`, `COMPLETED` or `CANCELLED`. A `PLANNED` sprint answers `409 CONFLICT` "Sprint has not started.", as the burndown does. Sprints exist only in Scrum projects, so a Kanban project cannot get here.

### 5.1 Example

A completed sprint. 26 points (10 tasks) were committed. One 3-point task was added after the start and finished. One committed 2-point task was taken out. 20 points (8 tasks) were done at the close; 7 points (2 tasks) were carried over.

```json
{
  "sprint": {
    "id": 42, "projectId": 3, "name": "MOB Sprint 4", "status": "COMPLETED",
    "startDate": "2026-11-23", "endDate": "2026-12-04", "endedOn": "2026-12-04",
    "goal": "Users can reset their password",
    "goalAchieved": "PARTIALLY", "goalNote": "Email template still missing",
    "cancelReason": null
  },
  "live": false,
  "today": "2026-12-07",
  "committed":   { "tasks": 10, "points": 26 },
  "added":       { "tasks": 1,  "points": 3 },
  "removed":     { "tasks": 1,  "points": 2 },
  "completed":   { "tasks": 8,  "points": 20 },
  "carriedOver": { "tasks": 2,  "points": 7 },
  "notDone": null,
  "completionPercent": { "tasks": 80, "points": 77 },
  "unestimatedTasks": 0,
  "tasks": {
    "completed": [
      { "taskId": 501, "key": "MOB-41", "title": "Reset link email", "points": 5,
        "assignee": { "id": 7, "name": "Damir Gabaidullin" }, "deleted": false }
    ],
    "carriedOver": [],
    "removed": [],
    "addedAfterStart": [],
    "notDone": null
  }
}
```

(The task lists are shortened.) 20 of 26 points is 77 % (AC 18).

### 5.2 Fields

`sprint`:

| Field | Meaning |
| --- | --- |
| `id`, `projectId`, `name`, `status` | `status` is `ACTIVE`, `COMPLETED` or `CANCELLED`: show "Active", "Completed", "Cancelled". |
| `startDate`, `endDate` | The planned dates. |
| `endedOn` | The day it was closed or cancelled (UTC), else `null`. |
| `goal` | The Sprint Goal. |
| `goalAchieved`, `goalNote` | Closed sprints: `YES`, `PARTIALLY` or `NO`, and the optional note. `null` otherwise. |
| `cancelReason` | Cancelled sprints: the reason (AC 19). `null` otherwise. |

The numbers. Each is `{tasks, points}`; unestimated tasks count 0 points.

| Field | Meaning |
| --- | --- |
| `committed` | The tasks in the sprint when it started, with their estimates at that moment. |
| `added` | Tasks added after the start that were not committed. A task taken out and put back is not "added". |
| `removed` | Tasks taken out after the start and not put back. |
| `completed` | Ended sprint: the tasks done at the close or cancel. Active sprint: the tasks in the sprint that are done now. |
| `carriedOver` | Ended sprint: the tasks that were not done and moved on. `null` for an active sprint. |
| `notDone` | Active sprint: the tasks in the sprint that are not done yet. `null` for an ended sprint. |
| `completionPercent` | `completed / committed`, in tasks and in points, rounded half up. It can go above 100 when added work was finished. `null` when the committed value is 0 or `null`. |
| `unestimatedTasks` | Tasks in the report's lists without points. |
| `live` | `true` for an active sprint: show "In progress, numbers may change" (AC 21). |
| `today` | The server's date. |

`tasks`: the task lists (AC 22). Each list is in the order the tasks were in the sprint.

| List | Contains |
| --- | --- |
| `completed` | As `completed` above |
| `carriedOver` | As `carriedOver` above; `null` for an active sprint |
| `removed` | As `removed` above |
| `addedAfterStart` | As `added` above. These tasks also appear in the list of how they ended (completed, carried over, removed or not done yet). |
| `notDone` | Active sprint only; `null` for an ended sprint |

Each item:

| Field | Meaning |
| --- | --- |
| `taskId`, `key` | The task; link to it with the key. |
| `title` | Its current title. |
| `points` | The points used in the numbers ([§5.3](#53-frozen-and-live-data)), or `null` when not estimated. |
| `assignee` | `{id, name}` of the current assignee, or `null`. |
| `deleted` | `true` when the task has been deleted since: show the key without a link. |

Links (AC 23): the frontend builds them from `sprint.id`, to the Burndown chart of the same sprint (`GET /sprints/{id}/burndown`), and from `sprint.projectId` to the Velocity chart.

### 5.3 Frozen and live data

- **An ended sprint is frozen** (AC 20). Its numbers come from what was saved when it started and ended (PMP-39, PMP-41), so editing an old task later never changes them:
  - `committed`: the estimate saved at the start
  - `completed` and `carriedOver`: the estimate saved at the close or cancel
  - deleted tasks still count, because their result was saved
- **An active sprint is live:** `completed` and `notDone` use the tasks as they are now.
- **Removed tasks** are recorded, but their points were not saved. A removed task shows its committed estimate when it was committed, and its current estimate when it had been added after the start. So the `removed` points of a task added and then removed can change if its estimate is edited later.
- **Added tasks** show their saved end estimate when the sprint has ended with them in it, otherwise their current estimate.
- **Jira-imported sprints** have no saved start or end data. Their `committed`, `completed`, `carriedOver` and `completionPercent` are `null`; show "–", never 0. The lists come from what exists (usually nothing).
- Titles and assignees are always the current ones. Only the numbers are frozen.

---

## 6. Workload history report

`GET /api/v1/projects/{projectId}/reports/workload-history?from=2026-10-12&to=2026-12-06`

### 6.1 Query parameters

| Parameter | Values | Default | Invalid |
| --- | --- | --- | --- |
| `from`, `to` | Dates. Give both or neither. `from` is moved back to its Monday and `to` forward to its Sunday, so every column is a full week. | The **8 complete weeks before the current week** | `400` "Provide both from and to, or neither." / "'from' must not be after 'to'." / "The range cannot exceed 26 weeks." / "Future weeks cannot be chosen." |

- The current week can be chosen; a week after it cannot (AC 27).
- At most 26 weeks after moving the ends to Monday and Sunday.

### 6.2 Example

A Project Manager's view. Damir was at 110 % in two weeks.

```json
{
  "scope": "ALL",
  "today": "2026-12-07",
  "from": "2026-10-12",
  "to": "2026-12-06",
  "overallocatedPeople": 1,
  "people": [
    {
      "userId": 7,
      "name": "Damir Gabaidullin",
      "currentMember": true,
      "weeks": [
        { "start": "2026-10-12", "end": "2026-10-18", "thisProject": 60, "otherProjects": 50, "total": 110, "level": "OVERALLOCATED", "peakDates": ["2026-10-12", "2026-10-13"] },
        { "start": "2026-10-19", "end": "2026-10-25", "thisProject": 60, "otherProjects": 50, "total": 110, "level": "OVERALLOCATED", "peakDates": ["2026-10-19"] },
        { "start": "2026-10-26", "end": "2026-11-01", "thisProject": 60, "otherProjects": 20, "total": 80,  "level": "NORMAL", "peakDates": ["2026-10-26"] }
      ],
      "overallocatedWeeks": 2,
      "averageWeekly": 85,
      "highest": { "total": 110, "start": "2026-10-12", "end": "2026-10-18", "peakDates": ["2026-10-12", "2026-10-13"] }
    }
  ]
}
```

(Shortened to three weeks.)

### 6.3 Fields

| Field | Meaning |
| --- | --- |
| `scope` | `ALL` (every person) or `OWN` (only the caller's row). |
| `today` | The server's date. |
| `from`, `to` | The range actually used: a Monday and a Sunday. |
| `overallocatedPeople` | The team line: people over 100 % in at least one week of the range. `null` when `scope` is `OWN`, so the frontend hides it (AC 26). |
| `people` | One row per person ([§6.4](#64-who-appears)), sorted by `highest.total` (highest first), then name (ignoring case), then user id. |

Each person:

| Field | Meaning |
| --- | --- |
| `userId`, `name` | The person. |
| `currentMember` | `false` for someone who has left the project since: show them greyed, e.g. "(former member)". |
| `weeks` | One entry per week of the range, oldest first, exactly the Workload page's weekly bucket ([workload-docs.md §2](./workload-docs.md#2-workload-endpoint)): the week's **highest** day (not a sum or an average), its split, its `level` and every tied `peakDates`. |
| `overallocatedWeeks` | Weeks whose `level` is `OVERALLOCATED` (AC 25). |
| `averageWeekly` | The average of the weeks' `total`, rounded half up. |
| `highest` | The week with the highest `total` (the earliest on a tie): its `total`, `start`, `end` and `peakDates`. `total` is 0 when the person had no allocation. |

The levels are the Workload page's (one constant in the backend):

| `level` | Total |
| --- | --- |
| `NOT_ALLOCATED` | 0 % |
| `NORMAL` | 1–80 % |
| `NEAR_FULL` | 81–100 %: amber |
| `OVERALLOCATED` | over 100 %: red |

### 6.4 Who appears

- **Scope `ALL`** (PM, PO, SM):
  - every current project member who can be allocated (holds `ALLOCATION_VIEW_OWN`; Viewers never appear)
  - plus everyone who had a project allocation in this project during the range and has left the project since (AC 29)
- **Scope `OWN`:** only the caller, also when they had no allocation (a row of zeros).

### 6.5 How a day's workload is counted

The Workload page's definition ([workload-docs.md §1](./workload-docs.md#1-access-and-rules)) is used: the sum of the person's **project** allocations in this workspace's projects that day. Task allocations are part of a project share and never added. It has **two differences, because the report looks at the past**:

1. **Completed or archived projects** count only for the days **before** the project was completed or archived. Before PMP-63 a project's own date is `projects.closed_at` ([§8](#8-data-model)). An allocation in a project completed on 15 January counts up to 14 January (AC 28). This applies to this project too. The Workload page counts only `ACTIVE` projects, because it looks ahead.
2. **People who have left** the project or the workspace still count for the days they were members. Leaving already ends their running allocations on the day they leave and deletes their future ones ([allocations-docs.md](./allocations-docs.md)), so what remains is exactly their time as a member (AC 29). The Workload page shows current members only.

Also:

- **Allocations are not versioned.** If a past allocation was edited or deleted later, the report shows it as it is now. Always show the notice "Based on allocations as they are now." with a link to the Workload page (AC 30).
- Deleted allocations never count.
- Other projects are never named: only the `otherProjects` share is returned, as on the Workload page.

---

## 7. Errors

All errors have the common shape `{status, code, message, path, timestamp}` ([API conventions §4](./api-conventions.md)).

| Status, `code` | When | `message` |
| --- | --- | --- |
| `400 BAD_REQUEST` | A date range is invalid (see [§4.1](#41-query-parameters), [§6.1](#61-query-parameters)) or a date is malformed | As listed there |
| `401 AUTHENTICATION_ERROR` | Not signed in | |
| `403 ACCESS_DENIED` | Workload history for a Viewer (or anyone without `ALLOCATION_VIEW_OWN`) | |
| `404 RESOURCE_NOT_FOUND` | The project or sprint does not exist, or the caller is not a member of the project (workspace admins included) | "Project not found." / "Sprint not found." |
| `404 RESOURCE_NOT_FOUND` | Progress filter: `sprintId` or `milestoneId` missing, deleted, from another project, or a sprint filter in a Kanban project | "Sprint not found." / "Milestone not found." |
| `409 CONFLICT` | Sprint report of a `PLANNED` sprint | "Sprint has not started." |

---

## 8. Data model

**No new table.** The reports read:
- tasks and board columns
- the task history (STATUS moves, for completion dates)
- dependencies
- milestones
- task dates
- `sprints`, `sprint_commitments`, `sprint_scope_changes` and `sprint_outcomes`
- allocations

One new column, `projects.closed_at` (migration `V26__project_closed_at.sql`):

| Column | Meaning |
| --- | --- |
| `closed_at` | `timestamp with time zone`, nullable. When the project stopped being `ACTIVE`. `null` while it is `ACTIVE`. |

**Rules for PMP-63 (complete, archive, restore; Damir).** Every lifecycle change must keep `closed_at` right:

| Change | `closed_at` |
| --- | --- |
| `ACTIVE` → `COMPLETED` or `ARCHIVED` | set to now |
| `COMPLETED` → `ARCHIVED` | **kept** (the project already stopped on completion) |
| `COMPLETED` → `ACTIVE` (reopen), `ARCHIVED` → `ACTIVE` (restore) | cleared to `null` |
| `ARCHIVED` → `COMPLETED` (restore to the previous state) | kept |

- V26 fills `closed_at` with `updated_at` for projects that are already `COMPLETED` or `ARCHIVED`, the best date available.
- The previous state needed for restore is PMP-63's own column.

---

## 9. Frontend flows

All three are new entries in the project's **Reports** section, next to Time, Burndown and Velocity.

- **Kanban** (`project.template === "KANBAN"`): hide the Sprint report and the Progress report's sprint filter.
- **Viewers:** hide Workload history (the API answers `403`).
- **URL filters (AC 3):** keep every filter in the page address (`?from=&to=&sprintId=&milestoneId=` for Progress, `?sprintId=` for Sprint, `?from=&to=` for Workload history). Opening the same address gives the same report.

### 9.1 Progress report

1. Call `GET /projects/{projectId}/reports/progress` with the filters from the URL. Without dates the backend uses the last 30 days.
2. Filters:
   - a date range for the trend
   - a sprint selector: every sprint of the project, from `GET /projects/{id}/sprints` and `GET /projects/{id}/sprints/history`
   - a milestone selector from the Milestones list
3. Summary:
   - "20 / 50 points (40 %)" and "8 / 20 tasks", with In progress and To do
   - with `percentBasis: "TASKS"`, show the percentage on the task line
   - the unestimated notice when `unestimatedTasks > 0`
4. Breakdowns: three bar groups (type, priority, assignee), done versus total.
5. Milestones: a list with target date, status badge and progress bar, each linking to the milestone page.
6. Risks: three numbers. Overdue opens the task list with `overdueOnly=true`, blocked with `blockedOnly=true` (plus the report's sprint / milestone filters), and conflicts open the Timeline. When a number is 0, show it without a link.
7. Trend: a chart of `created` and `completed` per entry of `trend`, labelled with `start`.

### 9.2 Sprint report

1. **Selector:** the `ACTIVE` sprint (from `GET /projects/{id}/sprints`), then the ended sprints from `GET /projects/{id}/sprints/history?page=0&size=20`, which are now newest first. Load more pages when the list is scrolled. Never offer `PLANNED` sprints (AC 16).
2. **Default:** the **last ended** sprint, which is the first item of the history. When there is none, the active sprint. When there is no started sprint at all, show "No sprint has started yet."
3. Call `GET /sprints/{sprintId}/report`.
4. **Header:**
   - name, dates, status badge, goal
   - for a completed sprint, "Goal achieved: Yes / Partially / No" and the note
   - for a cancelled sprint, "Cancelled" and the reason
5. **`live: true`:** the label "In progress, numbers may change".
6. **Numbers:** a small table with Committed, Added, Removed, Completed, Carried over (or Not done yet for an active sprint) and Completion %, each in points and tasks. Show `null` as "–".
7. **Task lists:** four collapsible groups (Completed, Carried over, Removed, Added after start; for an active sprint "Not done yet" instead of Carried over), with key, title, points and assignee. A `deleted` task shows its key without a link.
8. **Links:** "View burndown" (the Burndown page for this sprint) and "View velocity".

### 9.3 Workload history

1. Call `GET /projects/{projectId}/reports/workload-history` with the dates from the URL. Without dates the backend uses the last 8 complete weeks. Disable weeks after the current one in the picker.
2. **Table:**
   - one row per person, one column per week
   - each cell shows `total` % with the level's colour (and an icon or label, not only colour)
   - the tooltip shows `thisProject` / `otherProjects` and the `peakDates`
   - former members are greyed
3. **Per-person columns:** Overallocated weeks, Average, Highest (with its week).
4. **Team line** above the table when `overallocatedPeople` is not `null`: "1 person was overallocated in at least one week".
5. Always show "Based on allocations as they are now." and a link to the Workload page for the coming weeks.

### 9.4 Exports (PMP-56)

The PDF and CSV exports use the same backend services, so an export contains exactly these responses: same filters, same role rules. Nothing in this document is calculated differently for an export.

---

## 10. What the API reveals

| Endpoint | Reveals |
| --- | --- |
| All | Nothing about projects the caller is not a member of: `404`, as for a missing one |
| Progress | Assignee names and counts, as the task list already does |
| Sprint | Task keys, titles and assignees of the sprint, as the task list does; deleted tasks only by key and title |
| Workload history | For `OWN`, only the caller's own row. For `ALL`, also former members, but never other projects' names or ids |

---

## 11. Implementation status

As of 8 Dec 2026:

| Part | Status |
| --- | --- |
| This contract | Written before the code |
| `V26__project_closed_at.sql`, `Project.closedAt` | Done; PMP-63 must set and clear it ([§8](#8-data-model)) |
| Sprint history newest first and paginated (PMP-169) | Done |
| `overdueOnly` task-list filter | Done |
| Progress report | Done (`report/services/ProgressReportService`, `ProgressReportCalculator`) |
| Sprint report | Done (`SprintReportService`, `SprintReportCalculator`) |
| Workload history report | Done (`WorkloadHistoryService`, `WorkloadHistoryCalculator`) |
| Tests | Calculator tests per rule, access tests, and `ReportIntegrationTest` on PostgreSQL (AC 15, deleted tasks, history order) |
| Frontend (PMP-178), exports (PMP-56), acceptance test (PMP-179) | Not started |

---

## 12. Decisions

| Date | Decision |
| --- | --- |
| 7 Dec 2026 | No new permission. Progress and Sprint use `VIEW_WORK`; Workload history uses the Workload page's `ALLOCATION_VIEW_ALL` / `ALLOCATION_VIEW_OWN` rule. Non-members, workspace admins included, get `404`, as the story asks and as the Timeline and Workload page do. |
| 7 Dec 2026 | The completion date for the trend is the time of the task's last status move for tasks currently done, falling back to its creation time. Task history stores column names, not ids; this rule needs no names, so renamed columns cannot break it. |
| 7 Dec 2026 | Removed tasks: points are the committed estimate if the task was committed, else its current estimate. No migration to freeze them; only removed tasks that were added after the start can change later. |
| 7 Dec 2026 | Sprint report of a `PLANNED` sprint is `409` "Sprint has not started.", as the burndown. Kanban cannot reach it: sprints exist only in Scrum. |
| 7 Dec 2026 | Percentages are rounded half up (the story's 77 %). The milestones section keeps the Milestones page's own numbers so both pages match. |
| 7 Dec 2026 | The project's close date is a new column `projects.closed_at` (V26), added in this story because PMP-63 is not built yet; PMP-63 maintains it ([§8](#8-data-model)). Archiving a completed project keeps the completion date. |
| 7 Dec 2026 | The sprint selector uses the existing sprint lists; `GET /sprints/history` becomes newest first and paginated (PMP-169) instead of adding a report-only list. |
| 7 Dec 2026 | The overdue count needs a matching list, so the task list gets `overdueOnly=true` with the same rule. |
| 7 Dec 2026 | Workload history range edges move to Monday and Sunday, so every column is a full week; the Workload page clips instead, because it is not limited to whole weeks. |

## Exporting reports (PMP-56)

See [report-exports-docs.md](report-exports-docs.md) for all six export endpoints, the renderer and limits, audit behavior, and test instructions. Exporters reuse these report services, not duplicate calculations.


## SPR-184 — Multiple assignees

The [multiple-assignees contract](./multiple-assignees-docs.md) supersedes single-assignee assumptions in the examples above. Legacy scalar fields remain read-compatible; new task clients use `assigneeIds`.
