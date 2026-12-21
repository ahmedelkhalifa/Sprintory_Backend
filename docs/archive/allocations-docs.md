# Sprintory — Allocations API contract (R20, PMP-52)

**Status:** contract written before the code (4 Dec 2026) for the frontend (Alex). Backend (PMP-52, branch `features/allocations-pmp-52`) not started. Acceptance testing: Amir. See [§12 Implementation status](#12-implementation-status).
**Applies to:** backend `/api/v1/projects/{projectId}/allocations/**`, `/api/v1/allocations/**`, `/api/v1/tasks/{taskId}/allocations`, `/api/v1/projects/{projectId}/team-capacity/summary`, three new permissions, three audit actions and three notification types.
**Related:** [Roles and permissions](./roles-docs.md), [Projects](./projects-docs.md), [Tasks](./tasks-docs.md) (task dates, subtasks, soft delete), [Audit log](./audit-log-docs.md), [Notifications](./notifications-docs.md), [Time logging](./time-logging-docs.md), [Sprints](./sprints-docs.md) (capacity), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Requirements](./requirements.md) R20 and R21.

This document is the single reference for allocations. The backend implements it, the frontend builds the allocation screens against it, and acceptance testing checks it. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *"As a project manager, I want to allocate people to projects and tasks with a time share, so that capacity is planned deliberately."*

- **An allocation is a plan:** a percentage of a person's **full working time** for a project, or for a task inside it, over a period. Example: "Damir spends 60% of his time on this project from 5 to 30 January."
- It is **not**:
  - membership or roles (who may access the project and what they may do);
  - the task assignee (who is responsible for a task);
  - sprint availability and capacity (PMP-39, story points for one Scrum sprint);
  - time logs (PMP-49, time actually spent).
- **Two kinds:**
  - **Project allocation** (`task: null`): the person's share of their time for the project.
  - **Task allocation** (`task` set): a breakdown **inside** the person's project allocation. It is never added on top of it, so the same time is never counted twice.
- **Percent** is a whole number from 1 to 100. **Start date** is required. **End date** is optional; without it the allocation runs "until further notice".
- **No overlaps:** a person cannot have two overlapping project allocations in the same project, or two overlapping allocations on the same task. Periods that only touch (one ends on the 10th, the next starts on the 11th) are fine.
- **Over 100% is allowed.** A person's total across projects may exceed 100%. Saving is never blocked by it. Workload views and overallocation warnings are PMP-53.
- **Scrum and Kanban** work the same way.
- **Projects are private** ([API conventions §5](./api-conventions.md#5-private-projects-and-access-control)). Someone who cannot see the project gets `404`.
- **Read-only states:** in an archived workspace (`409 WORKSPACE_ARCHIVED`) or a `COMPLETED` / `ARCHIVED` project (`409 CONFLICT`), allocations can be read but not changed. Allocations of a completed or archived project are also left out of everyone's cross-project total.
- **Out of scope:** hours-based allocation, cost rates, approvals or requests by members, vacations and holiday calendars, automatic suggestions, skills, workload charts and overallocation warnings (PMP-53), and filling sprint availability (PMP-39) from allocations.

### Who can do what

| Action | Not in the workspace, or not in the project | Workspace admin, not in the project | Viewer | Member/Developer | Scrum Master, Product Owner | Project Manager |
| --- | --- | --- | --- | --- | --- | --- |
| See all allocations of the project (3.1, 3.6, 3.7) | 404 | allowed | 403 | **own only** | allowed | allowed |
| Create, edit, delete (3.2–3.4) | 404 | allowed | 403 | 403 | 403 | allowed |
| Load check for the dialog (3.5) | 404 | allowed | 403 | 403 | 403 | allowed |
| Be allocated | – | – | no | yes | yes | yes |

Three new permissions ([roles-docs.md §2](./roles-docs.md#2-permission-matrix)):

| Permission | Who | Meaning |
| --- | --- | --- |
| **`ALLOCATION_MANAGE`** | Project Manager, **and every workspace admin** (also when not a project member) | Create, edit and delete allocations; use the load check. Also sees every allocation of the project. |
| **`ALLOCATION_VIEW_ALL`** | Project Manager, Product Owner, Scrum Master | See every allocation of the project, read-only. |
| **`ALLOCATION_VIEW_OWN`** | every role except Viewer | See one's own allocations, read-only. **Only people who hold it can be allocated.** |

- The project response's `permissions` list contains these names. The `scope` and `canManage` fields of the allocation responses ([§2](#bodies)) also take the read-only states into account, so prefer them for showing or hiding pages and buttons. The backend checks again on every request.
- A person with several roles gets the widest view: a Developer who is also Scrum Master sees everything.

---

## 2. Endpoints at a glance

All paths are under `/api/v1`. Bodies are JSON in `camelCase`. Every endpoint needs the access-token cookie. Dates are `YYYY-MM-DD` strings with no time.

| # | Method | Path | Request | Success | Permission |
| --- | --- | --- | --- | --- | --- |
| 3.1 | GET | `/projects/{projectId}/allocations` | none | `200` + `AllocationListResponse` | `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE` (everyone); `ALLOCATION_VIEW_OWN` (only yourself) |
| 3.2 | POST | `/projects/{projectId}/allocations` | `AllocationRequest` | `201` + `AllocationSaveResponse` | `ALLOCATION_MANAGE` |
| 3.3 | PUT | `/allocations/{allocationId}` | `AllocationUpdateRequest` | `200` + `AllocationSaveResponse` | `ALLOCATION_MANAGE` |
| 3.4 | DELETE | `/allocations/{allocationId}` | none | `204` | `ALLOCATION_MANAGE` |
| 3.5 | GET | `/projects/{projectId}/allocations/load?userId=&startDate=&endDate=&percent=&taskId=&excludeAllocationId=` | none | `200` + `AllocationLoadResponse` | `ALLOCATION_MANAGE` |
| 3.6 | GET | `/tasks/{taskId}/allocations` | none | `200` + `TaskAllocationsResponse` | as 3.1 |
| 3.7 | GET | `/projects/{projectId}/team-capacity/summary` | none | `200` + `TeamCapacitySummaryResponse` | as 3.1 |

Also changed:

| Endpoint | Change |
| --- | --- |
| `ProjectResponse.permissions` (every project endpoint) | may contain `ALLOCATION_MANAGE`, `ALLOCATION_VIEW_ALL`, `ALLOCATION_VIEW_OWN` |
| `GET /workspaces/{workspaceId}/audit-log` | new actions `ALLOCATION_CREATED`, `ALLOCATION_UPDATED`, `ALLOCATION_DELETED` ([§6](#6-audit-log-and-notifications)) |
| `GET /notifications` | new types `ALLOCATION_ADDED`, `ALLOCATION_CHANGED`, `ALLOCATION_REMOVED` ([§6](#6-audit-log-and-notifications)) |

There is no endpoint that reads one allocation by id; the list carries everything. There is no list of deleted allocations and no restore.

### Bodies

```jsonc
// AllocationRequest (create)
{
  "userId": 7,                    // required; a project member who holds ALLOCATION_VIEW_OWN (not a Viewer)
  "taskId": null,                 // optional; null = project allocation; else a live top-level task of this project
  "percent": 60,                  // required, whole number 1–100
  "startDate": "2027-01-05",      // required; past dates are allowed
  "endDate": "2027-01-30",        // optional; null = until further notice; on or after startDate
  "note": "Release crunch"        // optional plain text, max 200; trimmed; null or blank = none
}

// AllocationUpdateRequest (edit; replaces all four fields)
{
  "percent": 40,
  "startDate": "2027-01-05",
  "endDate": null,
  "note": null
}
// The person and the task of an allocation never change. To move it, delete it and create a new one.

// AllocationResponse
{
  "id": 31,
  "projectId": 15,
  "user": { "id": 7, "name": "Damir Gabaidullin" },
  "task": null,                   // or { "id": 230, "key": "MOB-42", "title": "Fix login" }
  "percent": 60,
  "startDate": "2027-01-05",
  "endDate": "2027-01-30",        // null = until further notice
  "note": "Release crunch"        // null when none
}

// AllocationSaveResponse (create and edit)
{
  "allocation": { /* AllocationResponse */ },
  "warnings": [ /* AllocationWarning, possibly empty; saving succeeded anyway */ ]
}

// AllocationWarning (task shares that do not fit the project share, §4.2)
{
  "code": "EXCEEDS_PROJECT_ALLOCATION",   // or NO_PROJECT_ALLOCATION
  "date": "2027-01-12",                   // the day the frontend should name
  "taskTotal": 50,                        // the person's task allocations in this project on that day
  "projectPercent": 40                    // their project allocation on that day; 0 for NO_PROJECT_ALLOCATION
}

// AllocationListResponse (3.1)
{
  "scope": "ALL",                 // ALL: every member; OWN: only the caller ("My allocations")
  "canManage": true,              // the caller may allocate, edit and delete now
  "today": "2026-12-04",          // the server's date; use it for "current" and "this week"
  "people": [
    {
      "user": { "id": 7, "name": "Damir Gabaidullin" },
      "current": { /* AllocationResponse */ },   // the project allocation running today, or null
      "allocations": [ /* AllocationResponse: every live allocation of this person in this project,
                          project and task allocations, past, current and future */ ]
    }
  ]
}

// AllocationLoadResponse (3.5)
{
  "userId": 7,
  "startDate": "2027-01-05",
  "endDate": "2027-01-30",        // null when the period is open-ended
  "peakDate": "2027-01-19",       // the first day of the period with the highest total
  "thisProject": 60,              // the person's project allocation in this project on peakDate
  "otherProjects": 50,            // their project allocations in all other active projects of the workspace on peakDate
  "total": 110,                   // thisProject + otherProjects
  "warnings": [ /* AllocationWarning */ ]
}

// TaskAllocationsResponse (3.6)
{
  "scope": "ALL",
  "canManage": true,
  "allocations": [ /* AllocationResponse of this task, by startDate then id */ ]
}

// TeamCapacitySummaryResponse (3.7); PMP-53 adds fields to it later
{
  "scope": "ALL",                 // as in 3.1
  "canManage": true,
  "weekStart": "2026-11-30",      // Monday of the current week (server date)
  "weekEnd": "2026-12-06",        // Sunday
  "allocatedThisWeek": 4,         // scope ALL: people with a project allocation here this week; null for OWN
  "myAllocationThisWeek": null    // scope OWN: the caller's highest project allocation here this week, 0 if none; null for ALL
}
```

- `canManage` is `true` when the caller has `ALLOCATION_MANAGE`, the workspace is not archived and the project is `ACTIVE`.
- `user.name` is the person's full name, like `{id, name}` elsewhere.
- Allocation ids are looked up inside the allocation's project. An id from a project the caller cannot see gives the same `404` as a missing one.

---

## 3. Endpoints in detail

### 3.1 List the project's allocations (Allocations page)

`GET /api/v1/projects/{projectId}/allocations`

- **Who:** `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE` → `scope: "ALL"`; otherwise `ALLOCATION_VIEW_OWN` → `scope: "OWN"`; a Viewer gets `403`. Allowed in archived workspaces and completed or archived projects.
- **Rows (`people`):**
  - `ALL`: **one row per current project member who holds `ALLOCATION_VIEW_OWN`** (everyone but Viewers), **including people with no allocation** (`current: null`, `allocations: []`). Sorted by name ignoring case, then user id.
  - `OWN`: exactly one row, the caller's.
  - People who left the project or became Viewer-only have no row.
- **`current`:** the person's project allocation whose period contains today, or `null`.
- **`allocations`:** every live allocation of the person in this project, both kinds, past ones included. Sorted by `startDate`, then project allocations before task allocations, then id.
- **Left out:** deleted allocations, and allocations of soft-deleted tasks (they come back when the task is restored).
- No paging: a project has a bounded number of members.
- **Errors:** `401`; `403` (a Viewer); `404` "Project not found.".

### 3.2 Create an allocation

`POST /api/v1/projects/{projectId}/allocations`

- **Who:** `ALLOCATION_MANAGE` (Project Manager, workspace admin). Workspace active, project `ACTIVE`.
- **Rules:**
  - `userId` must be a member of this project who holds `ALLOCATION_VIEW_OWN`. A Viewer-only member, a non-member, or a missing id gives `400` "Only project members with a role other than Viewer can be allocated.".
  - `percent` is a whole number from 1 to 100. `0`, `101` or a missing value gives `400 VALIDATION_ERROR`. A text value gives `400` "Malformed request body.".
  - `startDate` is required. `endDate` is optional; when given, it must be on or after `startDate`, otherwise `400` "The end date must be on or after the start date.". Both may be in the past.
  - `note` is optional plain text, at most 200 characters, trimmed; a blank note is stored as `null`. Render it as text, never as HTML.
  - `taskId`, when given, must be a live task of this project, otherwise `400` "Only live tasks of this project can be allocated.". A **subtask** gives `400` "Subtasks cannot be allocated. Allocate the parent task.".
  - **Overlap:** the person must not already have a live allocation **of the same kind and target** whose period overlaps (both bounds inclusive): another project allocation in this project, or another allocation on the same task. Otherwise `409 ALLOCATION_OVERLAP`, with a message naming the existing one ([Error messages](#error-messages)). A project allocation and a task allocation never conflict with each other.
  - The overlap check runs under the project row lock, so two requests at the same moment run one after the other: the second one sees the first and gets the `409` (criterion 27).
- **Warnings:** for a task allocation, and for a project allocation of a person who has task allocations, the response carries the task-share warnings of [§4.2](#42-task-shares-and-warnings) for the allocation's period. They never block the save.
- **Side effects:** an audit entry `ALLOCATION_CREATED`, and an `ALLOCATION_ADDED` notification to the person (not when they allocated themselves) ([§6](#6-audit-log-and-notifications)).
- **Response `201`:** `AllocationSaveResponse`.
- **Errors:** `400 VALIDATION_ERROR`; `400 BAD_REQUEST`; `401`; `403`; `404` "Project not found."; `409 ALLOCATION_OVERLAP`; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT` (project completed or archived).

### 3.3 Edit an allocation

`PUT /api/v1/allocations/{allocationId}`

- **Who:** `ALLOCATION_MANAGE` in the allocation's project. Workspace active, project `ACTIVE`.
- **Full replace** of `percent`, `startDate`, `endDate` and `note`. Leaving out `endDate` or `note` (or sending `null`) clears it. The person and the task stay as they are.
- **Rules:** as in 3.2. The overlap check ignores the allocation being edited.
- **Warnings:** as in 3.2. For a project allocation, they cover its old and new period together (from the earlier start to the later end), so shortening or lowering a project allocation under its task allocations is reported.
- **Side effects:** an audit entry `ALLOCATION_UPDATED` listing only the fields that actually changed, and an `ALLOCATION_CHANGED` notification to the person. A save that changes nothing writes no entry and sends nothing, and answers `200`.
- **Response `200`:** `AllocationSaveResponse`.
- **Errors:** as in 3.2, plus `404` "Allocation not found." (missing, deleted, on a deleted task, or in a project the caller cannot see).

### 3.4 Delete an allocation

`DELETE /api/v1/allocations/{allocationId}`

- **Who:** `ALLOCATION_MANAGE`. Workspace active, project `ACTIVE`.
- **Effect:** a soft delete. The allocation disappears from every list and total and is never shown again.
- **Side effects:** an audit entry `ALLOCATION_DELETED` with the allocation's values, and an `ALLOCATION_REMOVED` notification to the person.
- **Response:** `204`. Deleting it again gives `404` "Allocation not found.".
- **Errors:** `401`; `403`; `404`; `409 WORKSPACE_ARCHIVED`; `409 CONFLICT`.

### 3.5 Load check (the allocation dialog)

`GET /api/v1/projects/{projectId}/allocations/load?userId=7&startDate=2027-01-05&endDate=2027-01-30&percent=60&taskId=&excludeAllocationId=`

The dialog calls this whenever the person, the percent or the dates change, and shows the result **before** saving. It changes nothing.

- **Who:** `ALLOCATION_MANAGE`. Allowed in read-only states (it only reads), although the dialog is not offered there.
- **Parameters:**

  | Parameter | Required | Meaning |
  | --- | --- | --- |
  | `userId` | yes | the person, with the same rule as in 3.2 |
  | `startDate` | yes | the period being planned |
  | `endDate` | no | left out = open-ended; must be on or after `startDate` |
  | `percent` | yes | 1–100, the value in the dialog |
  | `taskId` | no | given = a task allocation is being planned (same rules as in 3.2) |
  | `excludeAllocationId` | no | when editing: the allocation being edited, which is then replaced by the values above. An id that is not a live allocation of this person in this project is ignored. |

- **The total** (criteria 9–12), calculated as if the planned allocation were saved:
  - For every day of the period, add the person's **project allocations** (`task: null`) in **this project** and in **every other `ACTIVE` project of the same workspace**. Task allocations are never added: they are already part of a project share. Deleted allocations do not count.
  - `peakDate` is the first day with the highest total. `thisProject`, `otherProjects` and `total` are the values **on that day**, so the line always adds up. This is the peak, not a sum over the period: 50% in another project for only part of January gives `otherProjects: 50` on the days it overlaps.
  - For a **project** allocation, `thisProject` is the entered `percent` (overlaps in this project are refused anyway). For a **task** allocation, `thisProject` is the person's existing project allocation here on `peakDate`, because the task allocation is part of it.
  - Other projects are **never named**, only their sum. Completed and archived projects are not counted.
- **`warnings`:** the task-share warnings of [§4.2](#42-task-shares-and-warnings) for the period, with the planned allocation included. The save response repeats the same check.
- **Errors:** `400 BAD_REQUEST` (a missing or invalid parameter, `percent` out of range, `endDate` before `startDate`, a person or task that cannot be allocated, with the messages of 3.2); `401`; `403`; `404` "Project not found.".

### 3.6 A task's allocations (task page)

`GET /api/v1/tasks/{taskId}/allocations`

- **Who:** as 3.1 in the task's project. `scope: "OWN"` returns only the caller's allocations on this task.
- **Rules:** the task must be live and visible. A subtask gives `400` "Subtasks cannot be allocated. Allocate the parent task." (the frontend hides the section for subtasks).
- **Response `200`:** `TaskAllocationsResponse`, sorted by `startDate`, then id.
- **Errors:** `400`; `401`; `403` (a Viewer); `404` "Task not found." (missing, deleted, or in a project the caller cannot see).

### 3.7 Team capacity card (project Overview)

`GET /api/v1/projects/{projectId}/team-capacity/summary`

- **Who:** as 3.1. A Viewer gets `403` (the card is hidden for Viewers). Allowed in read-only states.
- **This week** is Monday to Sunday around the server's date.
- **`scope: "ALL"`:** `allocatedThisWeek` = the number of current members (not Viewer-only) with a live project allocation in this project whose period overlaps this week.
- **`scope: "OWN"`:** `myAllocationThisWeek` = the caller's highest project allocation in this project on any day of this week; `0` when none.
- **PMP-53:** additive fields `workloadScope`, `overallocatedCount`, `topLoadedThisWeek`, `myPeakNext8Weeks`. See [workload contract](./workload-docs.md#3-existing-team-capacity-summary-additive) for exact JSON, member-only visibility and date windows. The original PMP-52 fields and permissions are unchanged.
- **Errors:** `401`; `403`; `404` "Project not found.".

### Error messages

Every error has the usual shape ([API conventions §4](./api-conventions.md)). Branch on `code`. The messages below are exact and can be shown as they are.

| Status, `code` | Where | `message` |
| --- | --- | --- |
| `400 VALIDATION_ERROR` | 3.2, 3.3 (`userId`, `percent`, `startDate`, `note`) | per field in `fieldErrors` |
| `400 BAD_REQUEST` | 3.2, 3.3, a text where a number or date is expected | "Malformed request body." |
| `400 BAD_REQUEST` | 3.2, 3.3, 3.5 | "The end date must be on or after the start date." |
| `400 BAD_REQUEST` | 3.2, 3.5, a non-member, a Viewer-only member or a missing user | "Only project members with a role other than Viewer can be allocated." |
| `400 BAD_REQUEST` | 3.2, 3.5, a task that is missing, deleted or in another project | "Only live tasks of this project can be allocated." |
| `400 BAD_REQUEST` | 3.2, 3.5, 3.6, a subtask | "Subtasks cannot be allocated. Allocate the parent task." |
| `400 BAD_REQUEST` | 3.5, a missing or invalid parameter | "'userId' is required." / "Invalid value for 'startDate'." and the like |
| `400 BAD_REQUEST` | 3.5, `percent` outside 1–100 | "'percent' must be between 1 and 100." |
| `403 ACCESS_DENIED` | any, without the permission | "You do not have access to this resource." |
| `404 RESOURCE_NOT_FOUND` | 3.1, 3.2, 3.5, 3.7 | "Project not found." |
| `404 RESOURCE_NOT_FOUND` | 3.3, 3.4 | "Allocation not found." |
| `404 RESOURCE_NOT_FOUND` | 3.6 | "Task not found." |
| `409 ALLOCATION_OVERLAP` | 3.2, 3.3, a project allocation | "Damir Gabaidullin already has 60% on this project from 2027-01-05 to 2027-01-30." (or "… from 2027-01-05 until further notice.") |
| `409 ALLOCATION_OVERLAP` | 3.2, 3.3, a task allocation | "Damir Gabaidullin already has 25% on MOB-42 from 2027-01-05 to 2027-01-30." |
| `409 CONFLICT` | every write, project `COMPLETED` / `ARCHIVED` | "Allocations are read-only when the project is completed or archived." |
| `409 WORKSPACE_ARCHIVED` | every write, workspace archived | "Workspace is archived." |

---

## 4. Calculations

All values are calculated on every request and never stored. "Today" is the current date in the **server's time zone** (workspaces have no time zone of their own). Calendar days are used, weekends included.

### 4.1 The peak (sweep line)

Each allocation becomes `+percent` on its start date and `-percent` on the day after its end date (never, for an open end). Sorting these changes by date and keeping a running total gives the total on every day; the highest value inside the period is the peak.

Example: 50% from 1 to 10 January and 60% from 5 to 20 January give 50% from 1 to 4 January, **110% from 5 to 10 January** (the peak), and 60% from 11 to 20 January.

The rule lives in one plain Java class, `AllocationLoad`, which receives already loaded allocations and never reads the database. PMP-53 reuses it for the workload tables.

### 4.2 Task shares and warnings

A task allocation is a breakdown of the person's project allocation. For every day of the checked period, the backend compares:

- `taskTotal`: the sum of the person's task allocations in this project on that day (live tasks only; the planned one included, the edited one replaced);
- `projectPercent`: the person's project allocation in this project on that day (`0` when there is none).

| `code` | When | `date` | Suggested message |
| --- | --- | --- | --- |
| `NO_PROJECT_ALLOCATION` | some day has `taskTotal > 0` and no project allocation | the first such day | *Amir has no project allocation on 5 Jan 2027. Task allocations are part of the project allocation.* |
| `EXCEEDS_PROJECT_ALLOCATION` | some day has `taskTotal > projectPercent > 0` | the day with the largest excess (the first one on a tie) | *Amir's task allocations add up to 50% on 12 Jan 2027, but his project allocation is 40%.* |

- Each code appears **at most once**; both can appear together. An empty list means everything fits.
- Warnings never block saving (criteria 14, 15).
- For an open-ended period, "some day" includes every day after the last change.

---

## 5. Interaction with other features

| Event | Effect on allocations |
| --- | --- |
| A member is **removed from the project** (`DELETE /projects/{id}/members/{userId}`) | In the same transaction: allocations of theirs in this project that are **running today** end today (`endDate` = today); allocations that **start after today** are deleted. Past ones stay. Both kinds. |
| A member's roles are changed to **Viewer only** | The same as removal, in this project. |
| A member **leaves or is removed from the workspace** | The same, in every project of the workspace. |
| A **task is soft-deleted** | Its allocations are hidden from every list and ignored in every warning. They cannot be edited or deleted (`404`). |
| The **task is restored** | Its allocations count again, unchanged. |
| A task is **deleted permanently** or a project or workspace is deleted | Its allocations are deleted with it (database cascade). |
| The project becomes **`COMPLETED` / `ARCHIVED`** (PMP-63) | Allocations are read-only (`409 CONFLICT`) and no longer count in the person's total seen from other projects. |
| A person's **account is deleted** | Their allocations are deleted with it. |

- The ending or deleting on removal also covers allocations on soft-deleted tasks, so restoring such a task never brings back an allocation of someone who left.
- The ending or deleting on removal writes **no audit entry and no notification**. The removal itself is logged once, as for tasks and teams ([audit-log-docs.md](./audit-log-docs.md)).
- Allocations do not change task assignees, sprint capacity (PMP-39) or time logs, and none of those change allocations.

---

## 6. Audit log and notifications

**Audit log** ([audit-log-docs.md §4.3](./audit-log-docs.md#43-projects-area-project)), area `PROJECT`, target type `USER` (the allocated person), `project` = the allocation's project:

| `action` | Written when | `changes` |
| --- | --- | --- |
| `ALLOCATION_CREATED` | 3.2 succeeds | `task`: null → `MOB-42 Fix login` (task allocations only); `percent`: null → `60`; `startDate`: null → date; `endDate`: null → date (only when given); `note`: null → text (only when given) |
| `ALLOCATION_UPDATED` | 3.3 changes at least one field | for a task allocation first `task` (the same value on both sides, as context); then only the fields that changed, in this order: `percent`, `startDate`, `endDate`, `note` (old → new; `null` = until further notice / no note) |
| `ALLOCATION_DELETED` | 3.4 succeeds | `task` (task allocations only), `percent`, `startDate`, `endDate`: the values → null |

Refused requests, saves that change nothing and the automatic ending on removal write nothing.

**Notifications** ([notifications-docs.md §5](./notifications-docs.md#5-event-catalogue)), category `PROJECT_MEMBERSHIP` (in-app on, email off by default), to the **allocated person only**, never to the person who made the change:

| `type` | When | Open → `kind` | Example `message` |
| --- | --- | --- | --- |
| `ALLOCATION_ADDED` | 3.2 | `PROJECT` (project allocation) or `TASK` (task allocation) | *Ada Lovelace allocated you 60% to "Mobile App" from 5 Jan 2027 to 30 Jan 2027* |
| `ALLOCATION_CHANGED` | 3.3 with a real change | as above | *Ada Lovelace changed your allocation to "Mobile App": 40% from 5 Jan 2027 until further notice* |
| `ALLOCATION_REMOVED` | 3.4 | as above | *Ada Lovelace removed your allocation of 60% to "Mobile App" (5 Jan 2027 to 30 Jan 2027)* |

For a task allocation the message names the task (*… allocated you 25% to MOB-42 "Fix login" …*). Clicking an `ALLOCATION_*` notification of kind `PROJECT` should open the Allocations page of that project; kind `TASK` opens the task page, which has the Allocations section. The note is never sent.

---

## 7. Frontend flows (Alex)

Allocations work in **Scrum and Kanban**. Show and hide things from `scope` and `canManage`; the `permissions` of the project response decide whether to call the endpoints at all (a Viewer has none of the three).

### 7.1 Team capacity card (project Overview)

The card is shared with PMP-53, which adds workload parts to the same component later.

1. **Viewers** (no `ALLOCATION_VIEW_OWN`, `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE` in the project's `permissions`): no card, no call.
2. Otherwise load `GET /projects/{projectId}/team-capacity/summary`.
3. `scope: "ALL"`: show "**{allocatedThisWeek}** people allocated this week" and a button **"Allocations"**.
4. `scope: "OWN"`: show "My allocation this week: **{myAllocationThisWeek}%**" and a button **"My allocations"**.
5. Both buttons open the Allocations page.

### 7.2 Allocations page

A dedicated page with its own URL, for example `…/projects/{projectId}/allocations`, **not** a tab in the project navigation. It has a **"Back to Overview"** link and a link to the Workload page (PMP-53).

1. Load `GET /projects/{projectId}/allocations`. A `404` shows the normal "Not found" page; a `403` (Viewer) can show it too.
2. **Title:** "Allocations" for `scope: "ALL"`, **"My allocations"** for `scope: "OWN"`.
3. **One row per entry of `people`:** name, and the current project allocation, e.g. "60% · 5 Jan – 30 Jan 2027" or "60% · from 5 Jan 2027, until further notice". `current: null` shows "Not allocated now".
4. **Expanding a row** shows `allocations` over time, in the order given: past ones greyed out, task allocations indented with the task key and title (linking to the task), the note as plain text.
5. **When `canManage`:**
   - an **"Allocate"** button on the page (choose the person) and on each row (person preset);
   - **Edit** and **Delete** on each allocation.
6. **Delete:** confirm "Remove Damir's allocation of 60% (5 Jan – 30 Jan 2027)?", then `DELETE /allocations/{id}` and reload the list.
7. **Filter to one person:** support `?user={userId}` in the page URL, which expands that person's row and shows only it. PMP-53's "rebalance" shortcut opens the page this way. No backend parameter is needed.
8. On `409 CONFLICT` or `WORKSPACE_ARCHIVED` after any action, reload: the project became read-only (`canManage` turns `false`).

### 7.3 Allocation dialog (create and edit)

Fields: **person** (create only; the members from the page rows, so never a Viewer), **percent** (whole numbers 1–100, e.g. a number input with step 1), **start date**, **end date** (optional, with an "Until further notice" checkbox that clears it), **note** (plain textarea, max 200, with a counter). For a task allocation, the task is fixed (opened from the task page).

1. **Live check:** whenever the person, percent or dates change and the required fields are valid, call `GET /projects/{projectId}/allocations/load` with the dialog's values (`taskId` for a task allocation, `excludeAllocationId` when editing). Debounce it (e.g. 300 ms) and ignore answers to older requests.
2. **Total line** (project allocations): *"This project {thisProject}% + other projects {otherProjects}% = {total}%"*, with *"on {peakDate}"* when the period is longer than one day. Highlight it when `total` is over 100, but keep **Save** enabled. Never name other projects (the API does not send them).
3. **Warnings** (both kinds): show each entry of `warnings` with the messages of [§4.2](#42-task-shares-and-warnings). Save stays enabled.
4. **Save:** `POST /projects/{projectId}/allocations` or `PUT /allocations/{id}`. Show the returned `warnings` (if any) in a toast, then reload the list.
5. **Errors:** `400 VALIDATION_ERROR` → show `fieldErrors` under the fields. `409 ALLOCATION_OVERLAP` → keep the dialog open and show the message (it names the existing allocation). Other `400`s → show the message.
6. Dates are sent as `YYYY-MM-DD`. An end date before the start date can be prevented in the date picker; the API refuses it anyway.

### 7.4 Task page: Allocations section

1. **Top-level tasks only.** For a subtask, show no section and no "Allocate" action (criterion 17).
2. For people with `ALLOCATION_VIEW_OWN`, `ALLOCATION_VIEW_ALL` or `ALLOCATION_MANAGE`, load `GET /tasks/{taskId}/allocations` and list the entries: person, percent, period, note. `scope: "OWN"` shows only the caller's.
3. **When `canManage`:** an **"Allocate"** button opening the dialog with this task. **Suggest the task's dates** (criterion 18): when the task has both `startDate` and `dueDate` ([tasks-docs.md](./tasks-docs.md)), prefill them as the start and end date; the user can change them.
4. Edit and Delete as on the Allocations page.

### 7.5 Notifications

`ALLOCATION_ADDED`, `ALLOCATION_CHANGED` and `ALLOCATION_REMOVED` appear in the bell like the others. On click, kind `PROJECT` opens the Allocations page and kind `TASK` opens the task ([§6](#6-audit-log-and-notifications)).

---

## 8. Data model

Migration `V25__allocations.sql`.

| Table | Columns | Constraints |
| --- | --- | --- |
| `allocations` | `id`, `workspace_id`, `project_id`, `user_id`, `task_id` (nullable), `percent`, `start_date` (`date`), `end_date` (`date`, nullable), `note` (200, nullable), `deleted_at` (nullable), plus the four audit columns (`created_at`, `updated_at`, `created_by`, `updated_by`) | `ck_allocations_percent`: `percent between 1 and 100`; `ck_allocations_dates`: `end_date is null or end_date >= start_date`; indexes on (`user_id`, `start_date`), (`project_id`) and (`task_id`) |

- **`task_id` null means a project allocation.**
- **Overlaps are prevented by the service, not by the database.** Every allocation write takes the project row lock before its overlap check, and an overlap only matters inside one project, so concurrent writes are serialized. There is no exclusion constraint: any new write path (an import, a script) must take the same lock and run the same check.
- **Foreign keys:** `workspace_id`, `project_id`, `user_id` and `task_id` all **cascade on delete**.
- **Soft delete:** `deleted_at`; deleted rows are never listed or counted again.
- Also in V25: the three actions in `ck_audit_log_entries_action`, and the three types in `ck_notifications_type`.
- **Code:** `allocation/{models,repositories,services,controllers,dto,exceptions}`. `AllocationService` holds the rules. Every write checks the permission, then takes the project row lock (`ProjectRepository.lockById`), re-reads the project state, and only then checks the overlap and saves. `AllocationLoad` (plain Java) does the sweep-line calculations of §4.
- **Readers in other stories:** PMP-53 (workload) reads `allocations` and extends `AllocationLoad` and 3.7.

---

## 9. What the API reveals

| Endpoint | Reveals |
| --- | --- |
| Every allocation endpoint | Nothing about projects the caller cannot see: `404`, as for a missing one |
| `/allocations/{allocationId}` paths | Not whether an allocation exists in another project: the same `404` as a missing one |
| 3.5 | The person's **total** in other projects of the same workspace, never which projects or how it splits between them. Only to `ALLOCATION_MANAGE` holders, and only for members of their project. |
| 3.1, 3.6, 3.7 with `scope: "OWN"` | Only the caller's own allocations |
| 3.2, 3.5 | Not whether a user or task id exists outside the project: the same `400` as a missing one |

---

## 10. Known limitations

- **No hours, costs, approvals, vacations or holidays.** Percent of full time only, calendar days.
- **Former members have no row** on the Allocations page. Their past allocations stay in the table (for PMP-53's history) but are not listed.
- **Deleting a project allocation does not warn** about task allocations it leaves uncovered; the next save or load check on that person reports it.
- **No list of deleted allocations and no restore.** The audit log shows deletions to workspace admins.
- **"Today" uses the server's time zone.** Around midnight, a user in another time zone may see "current" or "this week" switch a few hours early or late.
- **Overallocation is not blocked by allocations.** The dialog shows the proposed peak; [PMP-53 workload](./workload-docs.md) provides the capacity warnings and workload views.

---

## 11. Decisions

| Date | Decision |
| --- | --- |
| 4 Dec 2026 | The load check is `GET /projects/{projectId}/allocations/load`, not the story's `/users/{id}/allocation-load?excludeProjectId=`: every other endpoint sits under the project, it uses the normal project access check, and one call returns the total and the task warnings. `excludeAllocationId` handles edits. |
| 4 Dec 2026 | A third permission, `ALLOCATION_VIEW_OWN` (every role but Viewer), next to the story's two. Code checks permissions, never role names, and it answers both "every member sees their own" and "only non-Viewers can be allocated". |
| 4 Dec 2026 | Workspace admins get `ALLOCATION_MANAGE` in every project of their workspace (criterion 8), and with it the full list, as the board does with `CONFIGURE_BOARD`; otherwise they could not find what to edit. |
| 4 Dec 2026 | Create, edit and delete are all audited (the story asks for changes and deletions); the target is the allocated person. Audit entries are a direct call in the transaction, as everywhere else; only the notification goes through an event. |
| 4 Dec 2026 | Notifications reuse the `PROJECT_MEMBERSHIP` preference category, so no new switch on the preferences page. |
| 4 Dec 2026 | The read-only rule for completed or archived projects answers `409 CONFLICT` in the service, as milestones and retros do. There is no PermissionEvaluator in this codebase. |
| 4 Dec 2026 | The dialog's total is the value on the peak day (`peakDate`), split into this project and other projects on that same day, so the line always adds up. |
| 4 Dec 2026 | The team capacity summary returns the allocation parts now (`allocatedThisWeek`, `myAllocationThisWeek`); PMP-53 adds the overallocated count, the top 3 and the 8-week peak to the same endpoint. |
| 4 Dec 2026 | No database exclusion constraint (and no `btree_gist` extension), unlike the story's technical notes. The project row lock taken by every write already serializes the overlap check, as time logging does for its daily cap; criterion 27 is covered by the lock and tested on PostgreSQL. |
| 4 Dec 2026 | A task page section has its own read endpoint (`GET /tasks/{taskId}/allocations`) instead of a filter on the grouped project list. |
| 4 Dec 2026 | On removal or a change to Viewer only, running allocations end today and future ones are deleted, without audit entries or notifications, like other cascaded removals. |

---

## 12. Implementation status

As of 4 Dec 2026:

| Part | Status |
| --- | --- |
| This contract | Written before the code (4 Dec), agreed with the backend owner |
| Permissions `ALLOCATION_MANAGE`, `ALLOCATION_VIEW_ALL`, `ALLOCATION_VIEW_OWN` | Done; matrix tested in `ProjectRoleTest` |
| `V25__allocations.sql`, entity, repository | Done; V25 applies on PostgreSQL 16 and `ddl-auto=validate` passes |
| `AllocationLoad` (peak, task-share warnings) | Done; `AllocationLoadTest` |
| Create, list, edit, delete (3.1–3.4, 3.6), audit entries | Done; `AllocationServiceTest` |
| Load check (3.5) and save warnings | Done; `AllocationServiceTest` |
| Team capacity summary (3.7) | Done; `AllocationServiceTest` |
| Notifications | Done; `AllocationServiceTest`, `NotificationListenerTest` |
| Ending and deleting on member removal (§5) | Done; `ProjectServiceTest`, `WorkspaceServiceTest` |
| Integration test on PostgreSQL (including two concurrent overlapping saves, criterion 27) | Done; `AllocationIntegrationTest`; `clean verify` green 4 Dec 2026 (1201 tests) |
| Frontend (Alex) and acceptance test (Amir) | Not started |
