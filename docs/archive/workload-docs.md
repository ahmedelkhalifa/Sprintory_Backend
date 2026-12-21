# Sprintory — Workload and overallocation (PMP-53)

**Status:** backend implementation prepared; full Maven/PostgreSQL verification required before merge. Frontend and acceptance testing are separate tasks.
**Dependency:** PMP-52 allocations (V25), [allocations contract](./allocations-docs.md), [roles](./roles-docs.md), [API conventions](./api-conventions.md).
**Scope:** read-only workload, daily/weekly tables, overallocation warnings and additions to the Team capacity card. Scrum and Kanban. No new table, permission, notifications or allocation write endpoint.

## 1. Access and rules

| Caller | Workload API | New workload fields on capacity summary |
| --- | --- | --- |
| Project Manager, Product Owner, Scrum Master | `ALL` | Count and top three |
| Other non-Viewer project member | `OWN` | Own peak only |
| Viewer-only member | 403 | Hidden |
| Non-member, including workspace admin who is not in this project | 404 | Hidden |

PMP-52's existing allocation summary is unchanged (workspace admins may manage allocations even without project membership). Use the new `workloadScope` field for the workload UI, not the existing allocation `scope`. A workspace admin who is a Developer still receives only their own workload. `canManage` means the caller has `ALLOCATION_MANAGE`, the workspace is not archived and the project is ACTIVE. Workspace admins may manage allocations as PMP-52 allows, but cannot obtain workload data for other members unless their project role grants `ALLOCATION_VIEW_ALL`.

Only current non-Viewer project members get rows, even in historical ranges. For each person, only live project allocations (raw `task_id IS NULL`) from ACTIVE projects in the same workspace count, and only if the person still has a non-Viewer membership in the allocating project and workspace membership. Dates are inclusive; a null end date is open-ended. Task allocations, removed members, deleted allocations, and completed/archived projects are excluded. The requested project itself contributes zero after completion/archive; the remaining active projects still count. Calendar days include weekends. Today is the server date, not the browser date. No holiday or time-log arithmetic.

`openTasks` is the current number of assigned, live top-level tasks in this project outside a DONE column; it is context only and not affected by the workload date range.

Levels (same constants for table and card):

| `level` | Total | Suggested appearance |
| --- | --- | --- |
| `NOT_ALLOCATED` | 0% | Grey, Not allocated |
| `NORMAL` | 1–80% | No highlight |
| `NEAR_FULL` | 81–100% | Amber and label/icon |
| `OVERALLOCATED` | >100% | Red and label/icon |

## 2. Workload endpoint

`GET /api/v1/projects/{projectId}/workload?granularity=week&from=2027-01-18&to=2027-01-24`

Authentication: existing access cookie, `withCredentials: true` / existing Axios client. Numeric project ID, ISO `YYYY-MM-DD` dates. No user ID parameter: the server selects the people visible to the caller.

| Query | Rules |
| --- | --- |
| `granularity` | `week` (default) or `day`, lowercase |
| `from`, `to` | Both omitted for defaults, or both supplied; inclusive, ordered dates |
| Weekly default | Current Monday to Sunday seven weeks later (56 calendar days) |
| Daily default | Today to today + 27 days (28 calendar days) |
| Weekly maximum | 26 Monday–Sunday buckets; a partial boundary week counts as one bucket |
| Daily maximum | 62 calendar days |

For arbitrary dates weekly buckets are clipped to the requested bounds, with interior weeks Monday–Sunday. Prefer Monday/Sunday bounds for the normal weekly UI. Invalid granularity, invalid/missing half of range, reversed range or exceeding the maximum returns `400 BAD_REQUEST`; malformed dates also return 400. Unauthenticated 401, Viewer 403, non-member 404. Read-only projects remain accessible.

Example `200` response (one visible person, one requested week):

```json
{
  "scope": "OWN",
  "canManage": false,
  "today": "2027-01-18",
  "granularity": "week",
  "from": "2027-01-18",
  "to": "2027-01-24",
  "people": [
    {
      "userId": 7,
      "name": "Damir Gabaidullin",
      "openTasks": 7,
      "buckets": [
        {
          "start": "2027-01-18",
          "end": "2027-01-24",
          "thisProject": 60,
          "otherProjects": 50,
          "total": 110,
          "level": "OVERALLOCATED",
          "peakDates": ["2027-01-21", "2027-01-22", "2027-01-23", "2027-01-24"]
        }
      ]
    }
  ],
  "warnings": [{ "userId": 7, "from": "2027-01-21", "to": "2027-01-24", "peak": 110 }]
}
```

- `people` is sorted by highest total in the visible range descending, then case-insensitive name, then user ID. Re-sort by name locally if requested. People with no allocations still receive a complete zero-filled bucket list.
- `buckets` are ordered by date. Daily buckets have the same start/end and one peak date. Weekly buckets use the maximum daily total, not a sum or an average. `peakDates` includes every tied date in chronological order. The split is from the earliest peak day (if tied days have different splits); thus `thisProject + otherProjects = total` always. Tooltip should identify this convention if multiple dates tie.
- `warnings` merges consecutive days above 100% within the requested range, even across week boundaries or changing totals, and shows the maximum of the merged period. Warnings are ordered by start date then user ID. No warning crosses the requested range boundary. Use `people` to resolve the name. No notification is sent.
- Other projects are never named; no IDs, task lists, allocation notes or individual other-project shares are returned.
- If there are no visible people, both arrays are empty. No client-side workload calculation is necessary.

## 3. Existing Team capacity summary (additive)

`GET /api/v1/projects/{projectId}/team-capacity/summary`

Keep the original `scope`, `canManage`, `weekStart`, `weekEnd`, `allocatedThisWeek`, `myAllocationThisWeek` fields and their PMP-52 meaning. New fields:

| Field | Workload ALL | Workload OWN | No workload access |
| --- | --- | --- | --- |
| `workloadScope` | `ALL` | `OWN` | null |
| `overallocatedCount` | distinct people with any day >100% in next 56 days | null | null |
| `topLoadedThisWeek` | up to 3 people | null | null |
| `myPeakNext8Weeks` | null | `{ total, level }` | null |

The next-eight-week warning/own peak window is today through today + 55 inclusive (does not include past days). Top three uses the current Monday–Sunday week and maximum daily total, sorted by total descending, case-insensitive name, user ID. People without allocations may appear if there are fewer than three allocated people. Example new ALL fields (alongside the original fields):

```json
{
  "workloadScope": "ALL",
  "overallocatedCount": 1,
  "topLoadedThisWeek": [
    { "userId": 7, "name": "Damir Gabaidullin", "total": 110, "level": "OVERALLOCATED" }
  ],
  "myPeakNext8Weeks": null
}
```

OWN example:

```json
{
  "workloadScope": "OWN",
  "overallocatedCount": null,
  "topLoadedThisWeek": null,
  "myPeakNext8Weeks": { "total": 110, "level": "OVERALLOCATED" }
}
```

Do not make another API call for the card. Show the warning line only when count > 0. Render Workload/My workload according to `workloadScope`; if null/missing hide workload additions (including for an older backend). For Viewer-only callers hide the card as PMP-52 requires. Preserve the existing allocations button and its scope/canManage rules.

## 4. Frontend handoff

- Work from merged PMP-52 frontend; reuse its Team capacity card and Allocations page. Add a dedicated route beside allocations, e.g. `/workspaces/:slug/projects/:projectId/workload`; use the actual existing route parameters. No new project navigation tab. Provide Back to Overview and a link to Allocations; enable the reciprocal Workload link only for workload-visible members.
- On initial load without saved granularity use Weekly; remember only the granularity in localStorage (guard with try/catch). Omit dates initially and for Today to get server defaults. For moving earlier/later send both dates shifted by the visible range length. Preserve date-only strings and avoid browser timezone shifts; use UTC date arithmetic or existing date-only helpers.
- Render one table component for both modes, with fixed name column and horizontal scrolling for daily view. Display current openTasks as context. Use the server level and peakDates, accessible labels/icons as well as color, and both percentages in tooltips. Do not fetch individual allocations or recompute totals from the visible project alone.
- Warnings are server-provided. Clicking a person/warning for rebalancing is enabled only with `canManage`; navigate to the existing allocations route with `?user=<userId>` (PMP-52 frontend contract). Preserve a return path to Workload and refetch after returning from allocation edits. Never link to an unnamed other project.
- Handle loading/empty/error states, 403/404, stale requests on range switches and expired authentication using the existing client. Do not cache workload indefinitely. No notification action.

## 5. Implementation and verification

- `AllocationLoad`: existing sweep line now expands bounded daily peaks, groups weekly buckets and merges warning periods. Pure arithmetic, no Spring/repositories.
- `WorkloadService`: validates dates/scope, fetches visible people, project allocation spans in one scalar query and open task counts in one aggregate query. No per-person database query. The summary reuses the same arithmetic and skips the task count query; existing allocation card fields remain compatible.
- `AllocationController`: GET workload and existing GET team-capacity summary. No changes to write endpoints, audit, notifications, or V25 schema.
- Unit tests cover exact daily/weekly examples, open-ended spans, partial weeks, ties, thresholds, warning merging and randomized sweep comparison. Integration tests exercise real PostgreSQL and HTTP permissions, task allocations, open task count, lifecycle filtering, ranges, capacity card and removed members. Run full `bash mvnw clean verify` on a development machine with Docker and Maven dependencies available. Never target a production database.
- UI acceptance and the requested end-to-end page timings (30 members, 8 weeks <2s / 62 days <3s) remain to be measured with the real frontend/backend; bulk queries and bounded date ranges support this, but do not claim a measured page SLA.

## 6. Decisions

- No migration, despite V26 availability: data is calculated on read from V25.
- Workload visibility follows the story's stricter member-only rule rather than inheriting PMP-52's workspace-admin exception. Existing allocation-only summary fields are unaffected.
- Weekly ties use the earliest peak day's split and list all peak dates; partial boundary weeks are clipped. The card's future warning horizon starts today, while its top three uses the whole current week.
