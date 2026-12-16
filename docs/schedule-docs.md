# Sprintory — Timeline / schedule API (PMP-48, backend PMP-153)

**Status:** task dates and schedule/dependency API implemented against main `e0130ad`. V20 is reserved for PMP-153. Milestones (PMP-46, V21) are integrated since 27 November 2026 ([§4](#4-milestones-pmp-46)). Full clean Maven verification on PostgreSQL passed on 26 November 2026: 1,066 tests, zero failures, errors or skipped tests; V20 applied successfully.

## 1. Dates on tasks

Existing endpoints under `/api/v1/projects/{projectId}/tasks` accept two optional ISO calendar dates (`YYYY-MM-DD`, years 0001–9999). They are returned on `TaskResponse`, including list, detail, creation, edit and move responses. Subtask editing is unchanged; subtasks do not participate in Timeline.

- `POST /api/v1/projects/{projectId}/tasks`: optional `startDate` and `dueDate`, both or neither.
- `PATCH /api/v1/projects/{projectId}/tasks/{taskId}`:

```json
{"startDate":"2026-11-10","dueDate":"2026-11-12"}
```

- Clear both using `{"clearDates":true}`. Omitted or null dates with no clear flag preserve the current dates. One non-null date, a reversed pair, or setting and clearing simultaneously returns `400 BAD_REQUEST`. Same-day dates are allowed. The date fields never change automatically, including on sprint carry-over.
- Date edits use `EDIT_TASKS`; a Viewer gets `403`. Existing task endpoint visibility rules remain unchanged (workspace admin who is not a project member gets `403` on task edits). An archived workspace gives `409 WORKSPACE_ARCHIVED`; a COMPLETED/ARCHIVED project gives `409 CONFLICT` for date-bearing creation or a date update/clear. Ordinary non-date task operations keep their existing behavior.
- `START_DATE` and `DUE_DATE` are separate `FIELD_CHANGED` history fields with ISO dates or `null` (including creation with dates). Only actual changes are logged, through direct `TaskStatusHistoryService.recordChange` calls in the same transaction. This follows CLAUDE.md rather than a separate `TaskDatesChanged` history event. Date/status edits lock the project; title-only edits do not. `@DynamicUpdate` prevents unrelated stale edits from overwriting a concurrent date change.

## 2. Read the Timeline

`GET /api/v1/projects/{projectId}/schedule`

Requires `VIEW_WORK` and actual project membership. A non-member (including a workspace admin who is not a project member) gets `404 RESOURCE_NOT_FOUND`. Viewers, completed/archived projects, and archived workspaces can read. Works for Scrum and Kanban.

Optional query parameters (all combine with AND):

| Parameter | Meaning |
| --- | --- |
| `assigneeId` | User ID |
| `statusId` | Project board column ID |
| `statusCategory` | `TODO`, `IN_PROGRESS`, `DONE` |
| `milestoneId` | Tasks linked to that milestone; an id of another project or a deleted milestone finds nothing |
| `sprintId` | Sprint ID |
| `type` | `STORY`, `TASK`, `BUG` |
| `hideDone` | `true` excludes DONE rows |
| `from`, `to` | Inclusive date window; include any bar overlapping the window; either bound may be omitted |

Invalid enum/date/ID/window inputs return 400. No pagination: the endpoint returns all matching rows. Filters apply to scheduled rows only; the Unscheduled panel and the milestones remain project-wide. Hidden endpoints suppress arrows, but do not suppress conflicts on visible rows. The global bounds remain the project's full scheduled range. A UI may extend its axis to include `today` when outside this range, or when there are no scheduled tasks; no dates are changed. Bars use their original dates even when they overlap a window boundary.

### Example response (200)

```json
{
  "today": "2026-11-26",
  "earliestStartDate": "2026-11-08",
  "latestDueDate": "2026-11-12",
  "canEditDates": true,
  "milestonesAvailable": true,
  "tasks": [
    {"id":10,"key":"PMP-10","title":"Backend","startDate":"2026-11-08","dueDate":"2026-11-10","statusCategory":"IN_PROGRESS","statusId":2,"statusName":"In Progress","type":"TASK","assigneeId":7,"assignee":"Ada Lovelace","sprintId":4,"milestoneId":null},
    {"id":11,"key":"PMP-11","title":"Frontend","startDate":"2026-11-10","dueDate":"2026-11-12","statusCategory":"TODO","statusId":1,"statusName":"To Do","type":"TASK","assigneeId":null,"assignee":null,"sprintId":4,"milestoneId":null}
  ],
  "dependencies": [{"id":21,"blockerId":10,"blockedId":11}],
  "milestones": [{"id":4,"name":"Beta release","targetDate":"2026-11-20"}],
  "conflicts": [{"type":"DEPENDENCY","taskIds":[10,11],"dependencyId":21,"milestoneId":null,"message":"PMP-11 starts before PMP-10 ends"}],
  "unscheduled": [{"id":12,"key":"PMP-12","title":"Testing","type":"TASK","statusCategory":"TODO","statusId":1,"statusName":"To Do","assigneeId":null,"assignee":null,"sprintId":null,"milestoneId":null,"blockerKeys":["PMP-11"],"blockedTaskKeys":[],"hint":"blocked by PMP-11, set dates to see it on the chart"}]
}
```

- `today` is calculated with `LocalDate.now()` in the server JVM's default time zone. Bounds are null when no task is scheduled. `canEditDates` is false for Viewers and read-only states; the chart itself is view-only for everyone. Do not use this field to enable dragging/rescheduling.
- `tasks` contains live top-level tasks only, ordered by start date then ID. No description/labels or subtask rows. `assignee` is a display name or null; use `assigneeId` for filtering. `statusCategory` is stable semantics, while `statusId` and `statusName` identify the actual column (use an icon, not just color). Use calendar-day arithmetic and inclusive finish (`end = dueDate + 1 day` for drawing bar width).
- `dependencies` contains only links whose two endpoints are visible and scheduled. Deleted tasks and retained links touching them are excluded from Timeline. An arrow goes from the inclusive finish edge of `blockerId` to the start of `blockedId`. DONE dependencies remain visible unless a row is hidden.
- `unscheduled` includes live top-level tasks with no dates, sorted by ID. Hints cover both incoming and outgoing live dependencies, including DONE links; this is informational, not an open-blocker count. Hints are null if no links.
- `conflicts` are computed from the complete live project schedule, then narrowed to conflicts with at least one visible task ID. They can contain a hidden counterpart, even though its arrow is absent. Paint visible bars identified by `taskIds` and arrows identified by `dependencyId`. For dependency conflicts IDs are `[blockerId, blockedId]`; for milestone conflicts there is one task ID. Scroll to the blocked row if visible, otherwise the visible blocker. Tooltips use `message`. A date edit that would create a new conflict asks for confirmation first ([§5](#5-confirming-a-schedule-conflict)); the Timeline itself is read-only.

## 3. Conflict calculation

`ScheduleConflicts.find(tasks, dependencies, milestones)` is a pure Java calculation using ID indexes. O(T + E + M) time and space. Inclusive boundary: a blocked task starting on the blocker's due date conflicts; starting the following day does not. Ignore a DONE blocker, regardless of the blocked task's status. Ignore unscheduled or missing endpoints. For milestones, an open scheduled task ending after (not on) its milestone's target date conflicts; DONE tasks do not. Conflicts are not stored and are recalculated on every read.

## 4. Milestones (PMP-46)

Milestones and the task link are defined in [milestones-docs.md](./milestones-docs.md) (table `milestones` and `tasks.milestone_id`, V21).

- `milestones` lists the project's **live** milestones as `{id, name, targetDate}`, in the milestone list's order (target date, then name). They are project-wide: the filters never hide a diamond. Deleted milestones never appear, and their tasks are already unlinked.
- Each row's `milestoneId` is its task's milestone (`ScheduleRepository.findRows`, from `tasks.milestone_id`; subtasks are not rows).
- `milestonesAvailable` is always `true` now; it stays in the response so existing clients keep working.
- A `MILESTONE` conflict: an open scheduled task whose `dueDate` is after its milestone's `targetDate` (same day is fine), message "`KEY` ends after milestone `name`". A diamond links to the milestone page (`/projects/{projectId}/milestones/{milestoneId}`, [milestones-docs.md §7.2](./milestones-docs.md#72-milestone-page)).
- Covered by `ScheduleIntegrationTest.milestonesAreDiamondsFilterRowsAndRaiseConflicts` (real milestones, filter, conflict, delete).

## 5. Confirming a schedule conflict

Added 15 Dec 2026 (feedback). Like a blocked task's move (`BLOCKED_TASK_CONFIRMATION_REQUIRED`, [dependencies-docs.md](./dependencies-docs.md)), new dates that would give a task a conflict it does not have yet are not saved until the user confirms.

**When it asks.** On `PATCH /api/v1/projects/{projectId}/tasks/{taskId}` with `startDate` and `dueDate` different from the current ones:

1. The project's schedule is evaluated twice with the §3 rules, once with the task's current dates and once with the new ones. Only conflicts involving this task count, on either side of a dependency: a blocked task that would start too early, and also a blocker whose due date would move past the start of a task it blocks.
2. A conflict is the same when its `type`, `dependencyId` and `milestoneId` are. A conflict the task already has never asks again, even if the new dates make it worse.
3. If the same request moves the task to another column, that column's category is used: moving a task to a `DONE` column with new dates never raises a milestone conflict, and a `DONE` blocker never conflicts. A `DONE` *blocked* task with an open blocker still conflicts, exactly as on the Timeline.
4. New conflicts and no `"confirmScheduleConflict": true` give `409 SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED`. **Nothing is saved**, including the other fields of the request.
5. With `"confirmScheduleConflict": true` the request saves exactly as before.

**It never asks** for `clearDates`, for dates equal to the current ones, for task creation (`POST`), or for subtasks (they are not on the Timeline and are edited through their own endpoint). Every earlier error comes first: `400` validation, `403` permission, `409 CONFLICT` / `WORKSPACE_ARCHIVED` for a read-only project or workspace.

**Response body.** The usual error fields plus `conflicts`, in the `GET /schedule` shape with the tasks and dates that clash. `blocker` and `blocked` appear on `DEPENDENCY` conflicts, `milestone` on `MILESTONE` conflicts; dates are the ones the request would save:

```json
{
  "status": 409,
  "code": "SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED",
  "message": "These dates create a schedule conflict. Save anyway?",
  "path": "/api/v1/projects/3/tasks/11",
  "conflicts": [
    {"type":"DEPENDENCY","taskIds":[10,11],"dependencyId":21,"milestoneId":null,
     "message":"PMP-11 starts before PMP-10 ends",
     "blocker":{"id":10,"key":"PMP-10","title":"Backend","dueDate":"2026-11-10"},
     "blocked":{"id":11,"key":"PMP-11","title":"Frontend","startDate":"2026-11-09"}},
    {"type":"MILESTONE","taskIds":[11],"dependencyId":null,"milestoneId":4,
     "message":"PMP-11 ends after milestone Beta release",
     "milestone":{"id":4,"name":"Beta release","targetDate":"2026-11-20"}}
  ]
}
```

**Frontend flow.** Show the conflicts (for example "PMP-11 would start before PMP-10 ends (10 Nov)") with *Save anyway* and *Cancel*. *Save anyway* resends the **same** body with `confirmScheduleConflict: true`. The flags combine: the schedule check runs before the column checks, so a request that also moves the task may then answer `BLOCKED_TASK_CONFIRMATION_REQUIRED` or `OPEN_SUBTASKS_CONFIRMATION_REQUIRED`; keep every flag already confirmed and add the new one. *Cancel* leaves the task unchanged.

**Implementation.** `ScheduleService.newConflicts` (`MANDATORY`, called by `TaskApiService.update` under the project lock and before the task changes) reuses `ScheduleConflicts.find`, so the prompt, the Timeline, the Progress report and the health card always agree. Covered by `ScheduleIntegrationTest` (blocked side with the HTTP body and confirm, blocker side, milestone, an existing conflict).

## 6. Database and performance

V20 adds nullable DATE columns, paired-date/inclusive-order CHECK, `(project_id, start_date)` index and history field constraint extension preserving earlier values. Existing tasks remain unscheduled. No changes to V19 or sprint date storage. The schedule uses scalar projections, one task query and one dependency query after authorization, no N+1 entity hydration. Read transaction uses repeatable read so tasks and links come from a consistent database snapshot. No new dependencies.

`ScheduleIntegrationTest` checks real PostgreSQL plus HTTP, and records backend and HTTP timings for 500 tasks / 499 links. The criterion of opening the chart within 3 seconds and smooth scrolling also depends on the frontend and must be measured end-to-end there. Do not treat the backend test alone as proof of UI performance.

## 7. Implementation / acceptance status

| Acceptance | Backend status |
| --- | --- |
| 1–5 | Date storage, history, validation, permissions and lifecycle implemented; tests added |
| 6–10 | Rows, ordering, arrows, hints and subtask exclusion implemented; tests added |
| 11 | Milestones and their ids returned (27 Nov, with PMP-46); marker rendering and link belong to the frontend |
| 12–16 | DONE filter, range, today, row data and supported filters implemented; rendering/navigation belongs to frontend; milestone filter implemented (27 Nov) |
| 17–19, 21 | Dependency conflicts and recalculation implemented; tests added |
| 20 | Milestone conflicts implemented on real milestones; unit and integration tests added |
| 22–25 | Membership, read-only states and Scrum/Kanban implemented; tests added |
| 26 | 500-row backend/HTTP test passed: 9 ms backend read, 32 ms HTTP read and JSON parse; frontend verification pending |
| Feedback, 15 Dec 2026 | Confirmation before saving dates that create a conflict ([§5](#5-confirming-a-schedule-conflict)); tests added |

Verification on 26 November 2026: clean Maven build succeeded (1,066 tests; 0 failures, 0 errors, 0 skipped). Flyway applied all 20 migrations on PostgreSQL 16.15. The 500-task / 499-dependency integration benchmark measured 9 ms for the backend read and 32 ms for HTTP read and JSON parsing on the local test machine. End-to-end frontend performance remains to be verified. Milestone integration was added on 27 November 2026 (PMP-46). To reproduce, run `bash ./mvnw -B clean verify` with Docker running.


## SPR-184 — Multiple assignees

The [multiple-assignees contract](./multiple-assignees-docs.md) supersedes single-assignee assumptions in the examples above. Legacy scalar fields remain read-compatible; new task clients use `assigneeIds`.
