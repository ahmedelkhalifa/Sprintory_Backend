# Sprintory — Time reporting API (R19, PMP-50)

**Backend:** builds on PMP-49 ([time logging](./time-logging-docs.md)). Migration V24 adds a live project/work-date index; no new table or write endpoint. **Verification:** regression tests are included; run `bash ./mvnw -B clean verify` locally and in CI before merging. The 2-second end-to-end acceptance criterion must be measured on the integrated frontend.

## 1. Endpoints and compatibility

All URLs start with `/api/v1`. Use existing cookie authentication (`credentials: 'include'`).

| Method and path | Response |
|---|---|
| `GET /tasks/{taskId}/time-entries` | Existing own-entry array (unchanged) |
| `GET /tasks/{taskId}/time-entries?mine=true` | Same own-entry array |
| `GET /tasks/{taskId}/time-entries?scope=mine` | Same own-entry array |
| `GET /tasks/{taskId}/time-entries?scope=all&page=0&size=50` | Report object, including direct subtasks; managers only |
| `GET /projects/{projectId}/time-entries` | Report object with the project/date/user filters below |
| `GET /tasks/{taskId}/time-summary` | Existing PMP-49 totals and `canLog` (unchanged) |

`scope=all` is an explicit opt-in to the new report contract. Do not send it to render the personal list. Old `mine=false` without `scope=all` is still rejected. The legacy own-task array remains unpaginated and includes direct entries only; both new reporting views paginate. Task `scope=all` covers all work dates, so its total equals the task's PMP-49 Logged total. It accepts `page` and `size` only. When called on a subtask, it includes that subtask only.

## 2. Project report query parameters

| Parameter | Type | Meaning |
|---|---|---|
| `userId` | Long, optional | Managers: select a single author; omitted = all authors. Other members: only own ID allowed; omitted = self. |
| `taskId` | Long, optional | Exact task or subtask ID; does not expand a parent to children in this project view. |
| `q` | String, optional, max 255 | Case-insensitive literal substring in task key or title. Combine with other filters; omit for all tasks. |
| `sprintId` | Long, optional | Current sprint of the parent or top-level task. Scrum only; Kanban returns 400. |
| `milestoneId` | Long, optional | Current milestone of the parent or top-level task. |
| `from` | ISO date, optional | Inclusive start; defaults to `to - 13 days`. |
| `to` | ISO date, optional | Inclusive end; defaults to server calendar today. |
| `page` | Integer, optional | Zero-based, default 0. |
| `size` | Integer, optional | Default 50; permitted 1–50. |

The default is 14 calendar dates including today. Send explicit local dates if the browser's local date differs from server today. An inverted or unsupported range returns 400. Filters are ANDed. Foreign or unmatched task/sprint/milestone IDs return an empty result, not information about another project. Dates filter `work_date`, not task creation or the date the user submitted the log. Sprint and milestone filters use **current associations**, not a snapshot at log time; moving a task changes subsequent reports. Subtasks inherit these associations from their parent but remain separate tasks in groups and search.

Example: `GET /api/v1/projects/12/time-entries?userId=8&from=2026-11-17&to=2026-11-30&page=0&size=50`

## 3. Report JSON

Both new report reads use the same shape:

```json
{
  "entries": {
    "content": [
      {
        "id": 73,
        "taskId": 42,
        "taskKey": "MOB-42",
        "taskTitle": "Implement validation",
        "user": {"id": 8, "name": "Alex Smith"},
        "workDate": "2026-11-28",
        "minutes": 90,
        "note": "Implemented validation"
      }
    ],
    "page": 0,
    "size": 50,
    "totalElements": 1,
    "totalPages": 1
  },
  "totalMinutes": 90,
  "byUser": [
    {"user": {"id": 8, "name": "Alex Smith"}, "totalMinutes": 90}
  ],
  "byTask": [
    {"taskId": 42, "taskKey": "MOB-42", "taskTitle": "Implement validation", "totalMinutes": 90}
  ],
  "byDay": [
    {"workDate": "2026-11-28", "totalMinutes": 90}
  ],
  "from": "2026-11-17",
  "to": "2026-11-30",
  "canViewAll": true
}
```

Task reports return `from: null`, `to: null`. `canViewAll` reflects the permission, not a write grant. `note` may be null. `entries.content` is newest work date first, then entry ID descending (stable tie-break). User groups are ordered by name then ID; task groups by key then ID; days newest first. Each aggregate array and `totalMinutes` includes **all matching rows**, not only `entries.content`. Each group array sums to `totalMinutes`; `entries.totalElements` counts individual logs. Empty result: empty arrays, zero total, zero totalPages. A page beyond the last is empty but the aggregates and totalElements remain unchanged. Distinguish this from a completely empty result.

## 4. Permissions, privacy and lifecycle

| Role | Task summary | Personal entries / My time | All entries / other authors |
|---|---|---|---|
| Project Manager | Yes | Yes | Yes |
| Product Owner | Yes | Yes | Yes |
| Scrum Master | Yes | Yes | Yes |
| Developer / Member | Yes | Yes | No (403) |
| Viewer | Yes | No new logs; normally empty personal list | No (403) |
| Non-member (including workspace admin without membership) | 404 | 404 | 404 |

`TIME_VIEW_ALL` is a project permission returned by the existing project/role API. A workspace admin may access all reports only when also a project member with that permission. Preserve PMP-49's existing edge case: a person who used to log time and later became a Viewer may still read their own historical entries, but cannot mutate them or see anyone else's. This is an intentional compatibility decision; ordinary Viewers have no entries. Former project members cannot read the project but managers can see their retained logs by name. If an account is physically deleted, its preserved author ID is returned with the name `Deleted user`; no email, password, or audit fields are exposed.

Reports are read-only, including COMPLETED or ARCHIVED projects and archived workspaces. Use PMP-49 POST/PUT/DELETE for own writes; `TIME_VIEW_ALL` never grants editing/deleting other authors' logs. Use existing `canLog` from the summary or the project permission and lifecycle to decide whether to show own-entry actions. All server-side checks still apply. Notes are plain text; render them as React text, not HTML or rich text.

Soft-deleted entries and tasks (including a deleted parent) are excluded. Restored tasks' surviving entries reappear; deleted entries do not. All reads are scoped to the requested project even for managers who belong to other projects.

## 5. Errors

Existing standard API error envelope; no new error codes.

| Status | Code | Meaning |
|---|---|---|
| 400 | `BAD_REQUEST` | Invalid scope, date, pagination, query or Kanban sprint filter |
| 400 | `INVALID_TIME_ENTRY` | Legacy unsupported `mine=false` |
| 401 | `AUTHENTICATION_ERROR` | Authentication required |
| 403 | `ACCESS_DENIED` | Missing `TIME_VIEW_ALL` or requesting another author without it |
| 404 | `RESOURCE_NOT_FOUND` | Project/task missing, deleted or inaccessible |

## 6. Frontend integration

1. Task Time section: continue using the personal list and summary. Show an All entries tab only with `TIME_VIEW_ALL`; load `scope=all` when selected. Show task key for children and author name, duration, date, plain-text note, overall total and `byUser`. Use pagination for this report. No additional frontend permission logic should replace API checks.
2. Reports → Time: initially request project entries without `userId`; managers render `byUser` as the author selector/overview. When a user is chosen, request again with their ID. Keep the unselected overview separately if the selector must remain visible. Other members use the same page without a selector. Viewers see task totals and normally an empty My time view.
3. Group by task (default) or by day in the UI: group the **currently loaded entry page** by taskId or workDate and use `byTask`/`byDay` for full group totals. Group rows may span pages. Changing grouping alone does not need another request; this is entry pagination, not group pagination. All groups and totals are available even when a group has no entries on the current page. If showing all group headers, indicate that detail rows follow the active entry page.
4. Reset `page=0` when filters change. Keep filters in requests for all pages and both author overview/detail calls. Render minutes using the PMP-49 duration helper. When totalElements is zero show “No time logged in this period.”
5. Reuse the PMP-49 dialog and mutations only for the caller's own entries with writable project/workspace and `LOG_TIME`. On success, refresh current reports, author overview, task summary and history as applicable. Use returned totals; never sum only the current page. For task or user selection, use IDs, not display names.

## 7. Backend and later reports

`TimeReportService` resolves membership, `TIME_VIEW_ALL`, effective user, and validated filters before calling `TimeReportRepository`. The repository uses parameterized SQL, a single shared WHERE clause across page/count/SUM/GROUP BY queries, stable ordering, and no per-row database calls. The service uses read-only REPEATABLE READ for one authorization/data snapshot. `V24__time_reporting.sql` adds a partial index on `(project_id, work_date DESC, id DESC)` for live entries; V23 is untouched. Existing time-entry mutations, locking and daily cap are unchanged. PMP-55 can reuse the authorized filtering/aggregate implementation without exposing it directly to untrusted input.

Regression coverage extends `TimeEntryIntegrationTest` (task/subtask totals, legacy responses, role restrictions, project isolation, departed authors, dates/search/sprint/milestone filters, deletion/restoration, read-only states, 5,000-entry pagination). The 5,000-entry test prints warmed HTTP latency; it verifies exact totals but does not impose a hardware-sensitive CI timing assertion. Measure the integrated page and confirm the <2 s acceptance criterion before closing the story.
