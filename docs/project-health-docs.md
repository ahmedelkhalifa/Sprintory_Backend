# Sprintory — Project health API contract (R24, PMP-57)

**Status:** contract written before the code (9 Dec 2026) for the frontend (PMP-184, Mobeen). Backend: PMP-183. Acceptance testing: PMP-185 (Aliaksandr). See [§10 Implementation status](#10-implementation-status).
**Applies to:** backend `GET /api/v1/projects/{projectId}/health` and `GET /api/v1/workspaces/{workspaceId}/projects/health?ids=`.
**Related:** [Reports](./reports-docs.md), [Schedule (Timeline)](./schedule-docs.md), [Milestones](./milestones-docs.md), [Workload](./workload-docs.md), [Burndown and velocity](./burndown-docs.md), [Tasks](./tasks-docs.md) (`overdueOnly`), [Projects](./projects-docs.md), [Roles](./roles-docs.md), [API conventions](./api-conventions.md), [Requirements](./requirements.md) R24.

This document is the single reference for the "Project health" card. The backend implements it, the frontend builds the card and the workspace labels against it, and acceptance testing checks it. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

The story: *"As a project manager, I want a dashboard that summarizes project status, so that I can see the health of the project at a glance."*

- The project **Overview** gets a new **"Project health"** card: four risk signals and one overall label. The existing Overview cards (sprint, progress, milestones, team capacity) do not change.
- The **workspace project cards** show the same label.
- **Nothing is stored.** Health is calculated by the backend on every request from data that already exists. The frontend never counts anything itself.
- **The numbers come from the same code as the other pages**, so they always match the Timeline, Workload, Milestones and Burndown pages and the task list's overdue filter.
- **Scrum and Kanban.** Kanban projects have no sprint, so their sprint signal is always empty.
- **Not real-time.** Load the card when the Overview opens; reload when the user comes back to it.

### Who can do what

| Action | Not in the project (workspace admins included) | Viewer | Member/Developer | Scrum Master, Product Owner, Project Manager |
| --- | --- | --- | --- | --- |
| See the health card and label | 404 | allowed | allowed | allowed |
| See the overallocation signal | — | hidden | hidden | shown |

- **No new permission.** Health needs only project membership (`VIEW_WORK`, which every role has, Viewers included).
- **Overallocation** uses the Workload page's rule ([workload-docs.md §1](./workload-docs.md#1-access-and-rules)): only roles with `ALLOCATION_VIEW_ALL` (PM, PO, SM) see it. For everyone else it is `null` **and does not affect their label**, so the label never reveals hidden data. A PM and a Developer can therefore see different labels for the same project.
- **A workspace admin who is not a project member** gets `404` from the single endpoint, as on the reports, Timeline and Workload pages, and the batch endpoint leaves that project out (its card shows no label). A workspace admin who is a member gets what their project role allows.

---

## 2. Endpoints at a glance

All endpoints need the access-token cookie. Responses are JSON, fields in `camelCase`, dates as `YYYY-MM-DD`.

| Method | Path | Permission | Success |
| --- | --- | --- | --- |
| `GET` | `/api/v1/projects/{projectId}/health` | project member | `200 ProjectHealthResponse` ([§3](#3-project-health)) |
| `GET` | `/api/v1/workspaces/{workspaceId}/projects/health?ids=1,2,3` | workspace member | `200 ProjectHealthResponse[]` ([§4](#4-labels-for-the-workspace-project-cards)) |

---

## 3. Project health

`GET /api/v1/projects/{projectId}/health`

### 3.1 Example

A Project Manager's view of an active Scrum project:

```json
{
  "projectId": 12,
  "lifecycleStatus": "ACTIVE",
  "today": "2026-12-09",
  "label": "AT_RISK",
  "reasons": ["OVERDUE_MILESTONES", "OVERDUE_TASKS", "SCHEDULE_CONFLICTS", "OVERALLOCATED_PEOPLE"],
  "signals": {
    "overdueTasks": 3,
    "scheduleConflicts": 2,
    "overallocatedPeople": 2,
    "overdueMilestones": [
      { "id": 5, "name": "Beta release", "targetDate": "2026-12-01" }
    ],
    "activeSprint": { "id": 42, "name": "Sprint 3", "burndownStatus": "ON_TRACK" }
  }
}
```

The same project seen by a Developer or a Viewer: `overallocatedPeople` is `null` and `OVERALLOCATED_PEOPLE` is not in `reasons`. The label here is still `AT_RISK` because of the overdue milestone.

A completed project (any role):

```json
{
  "projectId": 12,
  "lifecycleStatus": "COMPLETED",
  "today": "2026-12-09",
  "label": "COMPLETED",
  "reasons": [],
  "signals": null
}
```

### 3.2 Fields

| Field | Type | Meaning |
| --- | --- | --- |
| `projectId` | number | The project |
| `lifecycleStatus` | `ACTIVE`, `COMPLETED`, `ARCHIVED` | The project's state |
| `today` | date | The server's date the signals were calculated for. Use it, never the browser's clock |
| `label` | `HEALTHY`, `NEEDS_ATTENTION`, `AT_RISK`, `COMPLETED`, `ARCHIVED` | The overall label ([§3.4](#34-the-label)) |
| `reasons` | array of reason codes | Why the label is what it is, most serious first ([§3.4](#34-the-label)). Empty for `HEALTHY`, `COMPLETED` and `ARCHIVED` |
| `signals` | object or `null` | The four signals ([§3.3](#33-the-signals)). `null` for `COMPLETED` and `ARCHIVED` projects: nothing is calculated |
| `signals.overdueTasks` | number | Count of overdue tasks |
| `signals.scheduleConflicts` | number | Count of Timeline conflicts |
| `signals.overallocatedPeople` | number or `null` | Count of people overallocated in the next 8 weeks. **`null` = hidden** for this caller (not PM, PO or SM); never show it as 0 |
| `signals.overdueMilestones` | array of `{id, name, targetDate}` | The overdue milestones, in the Milestones page's order (target date, then name). Empty when there is none |
| `signals.activeSprint` | object or `null` | The `ACTIVE` sprint, `null` when there is none (always `null` in Kanban) |
| `signals.activeSprint.burndownStatus` | `ON_TRACK`, `AHEAD`, `BEHIND` or `null` | The Burndown page's label for that sprint. `null` when the sprint has no committed amount (e.g. imported from Jira) |

### 3.3 The signals

Each signal is calculated by the code of the page it links to, so the numbers are the same there.

| Signal | Rule | Same as |
| --- | --- | --- |
| Overdue tasks | Top-level, live (not deleted) tasks whose due date is **before** today and whose column is not in the `DONE` category. A task due today is not overdue; a task without a due date never is. | The task list with `overdueOnly=true` ([tasks-docs.md §3.2](./tasks-docs.md#32-list-and-search-a-projects-tasks)) and the Progress report's overdue risk ([reports-docs.md §4.4](./reports-docs.md#44-milestones-and-risks)) |
| Schedule conflicts | Dependency and milestone conflicts of the whole project ([schedule-docs.md §3](./schedule-docs.md#3-conflict-calculation)) | The Timeline's `conflicts` |
| People overallocated in the next 8 weeks | Current non-Viewer project members with at least one day above 100 % from today to today + 55 days, counting their project allocations in every `ACTIVE` project of the workspace ([workload-docs.md §3](./workload-docs.md#3-existing-team-capacity-summary-additive)). PM, PO and SM only. | The Team capacity card's `overallocatedCount` and the Workload page's warnings |
| Overdue milestones | Live milestones whose status is `OVERDUE`: some linked task is not done and the target date is before today ([milestones-docs.md §4](./milestones-docs.md#4-progress-and-status)) | The Milestones page |
| Active sprint | The `ACTIVE` sprint and its burndown status, in story points with working days (the Burndown page's defaults, [burndown-docs.md §3.6](./burndown-docs.md#36-the-status-label)) | The Burndown page opened without options |

**"Today":** tasks, milestones and workload use the server's date, as on their pages. The burndown status uses the UTC date, as the Burndown page does. They differ only around midnight.

### 3.4 The label

Checked in this order; the first that matches wins.

| `label` | When | Show |
| --- | --- | --- |
| `COMPLETED` | The project is `COMPLETED` | "Completed", neutral, no signals |
| `ARCHIVED` | The project is `ARCHIVED` | "Archived", neutral, no signals |
| `AT_RISK` | Any overdue milestone, **or** the active sprint's burndown status is `BEHIND` | "At risk", red |
| `NEEDS_ATTENTION` | Any overdue task, schedule conflict, or overallocated person (the last only when it is shown to the caller) | "Needs attention", amber |
| `HEALTHY` | None of the above | "Healthy", green |

`reasons` lists **every** signal that is present, not only the one that decided the label, in this fixed order:

| Reason | Present when | Hover text (suggested) |
| --- | --- | --- |
| `OVERDUE_MILESTONES` | `overdueMilestones` is not empty | "1 overdue milestone" / "2 overdue milestones" |
| `SPRINT_BEHIND` | `activeSprint.burndownStatus` is `BEHIND` | "Sprint 3 is behind schedule" |
| `OVERDUE_TASKS` | `overdueTasks > 0` | "3 overdue tasks" |
| `SCHEDULE_CONFLICTS` | `scheduleConflicts > 0` | "2 schedule conflicts" |
| `OVERALLOCATED_PEOPLE` | `overallocatedPeople > 0` (never when it is `null`) | "2 people overallocated in the next 8 weeks" |

An archived **workspace** does not change anything here: its projects keep their lifecycle state and are calculated normally.

---

## 4. Labels for the workspace project cards

`GET /api/v1/workspaces/{workspaceId}/projects/health?ids=12,15,18`

- `ids`: the project ids of the cards on the current page of `GET /workspaces/{workspaceId}/projects`. **1 to 100 ids**, comma-separated (`?ids=12,15,18`) or repeated (`?ids=12&ids=15`).
- Answers an **array of the same objects as [§3](#3-project-health)**, in the order of `ids`. Each object is exactly what `GET /projects/{id}/health` would return to the same person, so a card's label always matches the Overview's.
- **Projects are left out, without an error,** when the caller is not a member of them (workspace admins included), when they do not exist, or when they belong to another workspace. A repeated id is answered once. The frontend shows no label for a card that is missing from the answer.
- The caller must be a member of the workspace; otherwise `404` "Workspace not found.".
- Cost: each project is calculated on its own, a few small queries each. A page of 20 cards takes a fraction of a second; load the labels **after** the cards are shown.

---

## 5. Errors

All errors have the common shape `{status, code, message, path, timestamp}` ([API conventions §4](./api-conventions.md)).

| Status, `code` | When | `message` |
| --- | --- | --- |
| `400 BAD_REQUEST` | Batch: `ids` missing, empty, or more than 100 | "Provide between 1 and 100 project ids." |
| `400 BAD_REQUEST` | Batch: an id is not a number | The standard malformed-parameter message |
| `401 AUTHENTICATION_ERROR` | Not signed in | |
| `404 RESOURCE_NOT_FOUND` | Single: the project does not exist, or the caller is not a member of it (workspace admins included) | "Project not found." |
| `404 RESOURCE_NOT_FOUND` | Batch: the workspace does not exist or the caller is not a member of it | "Workspace not found." |

There is no `403`: every project member may see the card.

---

## 6. Data model

**No new table, column, migration or permission.** Health reads tasks and board columns, dependencies and task dates, milestones, sprints and their totals, and allocations, through the same queries as the pages listed in [§3.3](#33-the-signals).

---

## 7. Frontend flows

### 7.1 "Project health" card on the Overview

1. Call `GET /projects/{projectId}/health` when the Overview opens.
2. **Header:** the label with **colour, icon and text** (not colour alone): red "At risk", amber "Needs attention", green "Healthy". For `COMPLETED` / `ARCHIVED` show a neutral "Completed" / "Archived" badge and no signal rows (`signals` is `null`).
3. **Hover (or focus) on the label:** list the `reasons` as sentences, using the counts from `signals` (suggested texts in [§3.4](#34-the-label)). For `HEALTHY`: "No risks found."
4. **Four signal rows**, each with a count and a link. A signal at 0 (or an empty list) shows **"None" with a check icon** and no link.

| Row | Count | Link |
| --- | --- | --- |
| Overdue tasks | `overdueTasks` → "3 overdue tasks" | The task list with `overdueOnly=true` |
| Schedule conflicts | `scheduleConflicts` → "2 conflicts" | The Timeline |
| Overallocated people | `overallocatedPeople` → "2 people in the next 8 weeks" | The Workload page (`/workspaces/:slug/projects/:projectId/workload`, [workload-docs.md §4](./workload-docs.md#4-frontend-handoff)) |
| Overdue milestones | `overdueMilestones.length` → "1 overdue milestone" | One milestone: its page (`/projects/{projectId}/milestones/{milestoneId}`); several: the Milestones section |

5. **Overallocated people row:** show it **only when `overallocatedPeople` is not `null`**. Hide it entirely for Developers and Viewers; never show "None" in its place.
6. **Sprint:** the card does not repeat the sprint card. When `activeSprint.burndownStatus` is `BEHIND`, the hover reason names the sprint and may link to its Burndown page.

### 7.2 Workspace project cards

1. Load the project list as today (`GET /workspaces/{workspaceId}/projects`).
2. **After** the cards are shown, call `GET /workspaces/{workspaceId}/projects/health?ids=` with the ids of the cards on the page, and put each label on its card (same colours, icons, texts and hover as [§7.1](#71-project-health-card-on-the-overview)).
3. A card missing from the answer (a workspace admin who is not a member) shows no label.
4. Call it again for each new page or search result.

---

## 8. What the API reveals

| Endpoint | Reveals |
| --- | --- |
| Both | Nothing about projects the caller is not a member of: `404` for the single endpoint, left out of the batch |
| Both | Overallocation only to PM, PO and SM, as a count with no names; other projects are never named |
| Both | Milestone names and the active sprint's name, which every member already sees |

---

## 9. Acceptance criteria mapping

| AC | Covered by |
| --- | --- |
| 3 overdue tasks → "3 overdue tasks", link, "Needs attention" | `overdueTasks`, `OVERDUE_TASKS`, [§7.1](#71-project-health-card-on-the-overview) |
| 2 conflicts, link to the Timeline | `scheduleConflicts` |
| PM/PO/SM see overallocation, link to Workload | `overallocatedPeople` |
| Developer/Viewer: overallocation hidden and not in their label | `null`, [§1](#who-can-do-what), [§3.4](#34-the-label) |
| Overdue milestone → "At risk" | `overdueMilestones`, `OVERDUE_MILESTONES` |
| Active sprint Behind → "At risk" | `activeSprint.burndownStatus`, `SPRINT_BEHIND` |
| No signals → all "None", "Healthy" | [§7.1](#71-project-health-card-on-the-overview) step 4 |
| Hover shows the reasons | `reasons` |
| Workspace cards show the same label | [§4](#4-labels-for-the-workspace-project-cards) |
| Completed or archived → "Completed" / "Archived" | `label`, `signals: null` |
| Counts match Timeline, Workload, Milestones | [§3.3](#33-the-signals) |
| 1,000 tasks → card under 1 s | Aggregate queries and light projections only |

---

## 10. Implementation status

As of 9 Dec 2026:

| Part | Status |
| --- | --- |
| This contract | Written before the code |
| `GET /projects/{projectId}/health` | Done (`health/services/ProjectHealthService`) |
| `GET /workspaces/{workspaceId}/projects/health` | Done (same service, one shared calculation per project) |
| Label rules | Done (`health/services/ProjectHealth`) |
| Shared with other pages | `BurndownCalculator.status` (Burndown) and `WorkloadService.card` (capacity card) are now public so health reads the same values. Since PMP-197 the sprint label is read through `SprintService.activeSprintStatus`, shared with the assistant's suggested priorities |
| Tests | `ProjectHealthTest` (one per label rule) and `ProjectHealthIntegrationTest` on PostgreSQL (counts, hidden overallocation, batch, admin 404, completed project) |
| Frontend (PMP-184), acceptance test (PMP-185) | Not started |

---

## 11. Decisions

| Date | Decision |
| --- | --- |
| 9 Dec 2026 | No new permission and no stored data. Every member, Viewers included, sees the card; overallocation follows the Workload page's `ALLOCATION_VIEW_ALL` rule and is left out of the label for everyone else. |
| 9 Dec 2026 | A workspace admin who is not a project member gets `404`, like the reports, Timeline and Workload page; the batch leaves the project out instead of failing. |
| 9 Dec 2026 | `COMPLETED` and `ARCHIVED` projects return only their state as the label, with `signals: null`; nothing is calculated for them. |
| 9 Dec 2026 | The batch endpoint runs the same per-project calculation for each requested id (at most 100), instead of separate grouped queries, so a card's label can never differ from the Overview's. It takes the ids of the visible page rather than every project of the workspace. |
| 9 Dec 2026 | The sprint signal uses the Burndown page's defaults (story points, working days) and its UTC "today", so "Behind" here is exactly the label shown there. |
| 9 Dec 2026 | `reasons` lists every present signal in a fixed order (most serious first), not only the deciding one, so the hover can explain the whole card. |
