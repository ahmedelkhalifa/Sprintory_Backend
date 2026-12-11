# Complete, archive and hand over a project — PMP-63 / PMP-186

All paths below are relative to `/api/v1`. Authentication and the existing JSON error envelope are unchanged. No frontend code is changed by this backend patch.

## Project state and UI

`GET /projects/{projectId}` and the workspace project list return the existing project fields plus:

```json
{
  "status": "ARCHIVED",
  "readOnly": true,
  "closedAt": "2026-12-11T08:00:00Z",
  "archivedFrom": "COMPLETED",
  "archiveReason": "Finished",
  "archivedAt": "2026-12-11T09:00:00Z"
}
```

`ACTIVE`, `COMPLETED`, `ARCHIVED` are the only statuses. `readOnly` is true if the project is not active or its workspace is archived. It does not replace the caller's permissions. Disable all work/settings mutations when read-only, including task drag/drop, comments, chat, attachments, sprint actions, charter, dependencies, milestones, allocations and time entry edits. Keep read/report/download actions available according to existing permissions. Refresh project state after a lifecycle operation and on receiving a 409 read-only error. `closedAt` is the instant the project last left ACTIVE; archive of a completed project preserves it. `archivedFrom`, `archiveReason`, `archivedAt` are null after restore. The reason remains in audit history.

`GET /workspaces/{workspaceId}/projects` retains `q`, `page`, `size`. Default includes ACTIVE and COMPLETED, not ARCHIVED. `showArchived=true` includes all three. `status=ACTIVE|COMPLETED|ARCHIVED` selects exactly one state and takes precedence over `showArchived`. Existing frontend status filters can continue to use `status=ARCHIVED`; the ordinary project list must not force `status=ACTIVE` if it is meant to include completed projects. Archived projects are hidden from unscoped universal search. Their keys remain reserved.

## Lifecycle endpoints

The four POST operations return 200 and a full ProjectResponse. Show lifecycle actions to callers with `ARCHIVE_PROJECT`, subject to workspace and project state.

| Method and path | Request | Allowed state and outcome |
| --- | --- | --- |
| POST `/projects/{id}/complete` | `{"openTasks":"LEAVE_OPEN","lessonsLearned":"What we learned"}` | ACTIVE → COMPLETED |
| POST `/projects/{id}/archive` | `{"reason":"Paused"}` (body optional) | ACTIVE/COMPLETED → ARCHIVED |
| POST `/projects/{id}/restore` | No body | ARCHIVED → recorded predecessor |
| POST `/projects/{id}/reopen` | No body | COMPLETED → ACTIVE |

`openTasks` is required: `LEAVE_OPEN` or `CLOSE_AS_WONT_DO`. Lessons are optional plain text, max 10,000 characters; archive reason optional, max 1,000. Display text safely (no raw HTML rendering). A Scrum project with an ACTIVE sprint cannot be completed or archived. Planned sprints may remain. Normal project mutations return 409 `Project is read-only.` for completed/archived projects; archived workspace retains its existing error. No project key changes or project deletion are introduced. A non-manager member receives 403 for lifecycle actions; non-visible project 404. PM and workspace admin can manage the lifecycle using the existing permission. Workspace-level security revocation still follows existing workspace rules.

### Won't do

Task responses add `closedAsWontDo: boolean`. When true, display “Won't do” as a closure resolution instead of presenting it as ordinary unfinished work. The workflow column and status category are deliberately retained: moving to DONE would misrepresent delivery and sprint velocity. The closure summary treats these tasks as not delivered. The resolution is recorded in task history (`FIELD_CHANGED`, `field: RESOLUTION`). Reopening clears the resolution (history retained), returning the work to its original workflow state. Do not mark the task DONE in the frontend or count the resolution as completed work. This applies to live parent tasks and subtasks; soft-deleted work is excluded.

## Frozen closure summary

| Method and path | Response |
| --- | --- |
| GET `/projects/{id}/closure-summary` | Latest `{"id":42,"summary":{...}}`, 404 if none |
| GET `/projects/{id}/closure-summaries` | Array of summary IDs, newest first; empty when none |
| GET `/projects/{id}/closure-summaries/{summaryId}` | One saved summary belonging to that project |

Read access follows `VIEW_WORK`. The summary is an immutable snapshot, not recalculated by the live reports. The start date is project creation date, end date is completion date in UTC. Archiving an active project creates no snapshot. Reopening retains old snapshots; each subsequent completion creates a new ID. Legacy completed projects without snapshots are not given fabricated summaries.

Example response (abbreviated arrays):

```json
{
  "id": 42,
  "summary": {
    "projectId": 12, "projectKey": "PMP", "projectName": "Sprintory", "template": "SCRUM",
    "startDate": "2026-10-01", "endDate": "2026-12-11", "completedAt": "2026-12-11T08:00:00Z",
    "completedById": 5, "completedBy": "Project Manager", "openTasks": "CLOSE_AS_WONT_DO",
    "lessonsLearned": "Keep the sprint scope realistic.",
    "members": [{"userId": 5, "name": "Project Manager", "roles": ["PROJECT_MANAGER"]}],
    "deliveredTasks": 12, "notDeliveredTasks": 4, "deliveredSubtasks": 2, "notDeliveredSubtasks": 1,
    "tasks": [{"id": 91, "key": "PMP-91", "title": "Unfinished task", "parentTaskId": null,
      "status": "In Progress", "delivered": false, "closedAsWontDo": true}],
    "sprints": [{"id": 7, "name": "Sprint 1", "status": "COMPLETED", "startDate": "2026-10-01",
      "endDate": "2026-10-14", "completedAt": "2026-10-14T12:00:00Z", "committedPoints": 20, "completedPoints": 16}],
    "averageVelocity": 16.0, "averageOf": 1
  }
}
```

Parent and subtask counts are separate to prevent double counting. Average velocity uses the last three completed sprints with recorded points (null and zero sample count if none). Dates are ISO values in the API; use the existing frontend display date formatter.

## Asynchronous handover

Completed projects with a saved summary only. Request/status/download require `ARCHIVE_PROJECT` **and** actual project membership plus `VIEW_WORK`. An admin outside the project can still manage its state, but cannot export its private work. This deliberately does not broaden R04. Normal members cannot request or download the complete package. UUID is a job identifier, not a bearer token. No public S3 link.

| Method and path | Response |
| --- | --- |
| POST `/projects/{id}/handover-exports` (no body) | 202, job object; reuses own pending/unexpired package for same completion |
| GET `/projects/{id}/handover-exports` | 200, up to 20 recent jobs, newest first |
| GET `/projects/{id}/handover-exports/{jobId}` | 200, job object |
| GET `/projects/{id}/handover-exports/{jobId}/download` | 200, ZIP bytes, Content-Disposition and Content-Length, no-store |

```json
{
  "id": "2ee54a76-a6ba-489e-a496-1d105f97b4ca",
  "projectId": 12, "closureSummaryId": 42, "requestedBy": 5,
  "status": "READY", "requestedAt": "2026-12-11T08:10:00Z", "readyAt": "2026-12-11T08:10:07Z",
  "expiresAt": "2026-12-18T08:10:07Z", "sizeBytes": 18243, "error": null,
  "downloadUrl": "/api/v1/projects/12/handover-exports/2ee54a76-a6ba-489e-a496-1d105f97b4ca/download"
}
```

Statuses: QUEUED, RUNNING, READY, FAILED, EXPIRED. `readyAt`, `expiresAt`, `sizeBytes` may be null before ready. `downloadUrl` is null unless READY. Poll status every 3–5 seconds while pending and stop on terminal state or navigation. On failed/expired allow requesting another export; for an existing ready package show download and expiry. One pending job per project; a second manager receives 409 until it finishes. The frontend should use its authenticated blob helper, not open a public storage URL. If its API client already prefixes `/api/v1`, use the relative endpoint instead of double-prefixing. Existing report-download handling can be reused. An expired, wrong-project, missing or nonmember download is refused (404); visible callers without permission get 403. Request/list/status on a non-completed project returns 409. Archive temporarily prevents downloads; restore to COMPLETED allows a still-valid package. Reopening invalidates old packages, including pending jobs. A download already authorized and in progress is not retroactively revocable.

ZIP entries: `closure-summary.html` (standalone printable HTML), `closure-summary.json`, `tasks.csv` (UTF-8 BOM, spreadsheet-safe), `tasks.json`, `comments.json`, `history.json`, `attachments.json` and `attachments/<taskId>/<attachmentId>-<safe-name>.<ext>`. The manifest preserves original filenames and actual stored sizes, without storage keys. Attachment bytes are streamed, including optimized images as stored by the original attachment feature. Deleted task/attachment rows are excluded; deleted comment bodies are omitted, placeholder metadata remains. History refers to live tasks. The closure summary is frozen at completion; other exported content is a consistent read-only snapshot at generation. This is a handover package, not a database restore or full workspace backup. No credentials, direct S3 links, or project chat export are included.

## Errors and notifications

| Status | Meaning |
| --- | --- |
| 400 | Invalid input, enum or request length |
| 401 | Not authenticated |
| 403 | Visible caller lacks permission |
| 404 | Resource not visible/missing, missing summary, or unavailable download |
| 409 | Invalid transition, read-only project, active sprint, non-completed handover, competing job |

Use the server message. Active sprint conflict is exactly `Complete the active sprint first.`. Closed project write conflict is `Project is read-only.`. Chat errors use the existing STOMP error queue. Audit action `PROJECT_LIFECYCLE_CHANGED` records `status` and archive reason where applicable. New notification types `PROJECT_LIFECYCLE_CHANGED`, `PROJECT_HANDOVER_READY`, `PROJECT_HANDOVER_FAILED` use the project membership category, project identity and message. Lifecycle notices go to other project members; handover notices go to the requester. In-app lifecycle/handover notices are explicit, email uses the preference. Route notification clicks to the project and refetch state/job list. Ordinary project notifications and active sprint reminders/snapshots stop for closed projects; previously queued emails are not recalled.

## Backend operation and verification

Migrations V28–V30 extend the existing project lifecycle schema, append closure snapshots and add durable handover jobs. Historical archives lacking predecessor information are migrated with ACTIVE as their restore state. The worker claims persisted jobs with PostgreSQL row locking, one worker per backend process, one pending package per project. It uses existing local/S3 storage, so no additional AWS credentials or bucket are needed. Seven-day expiry starts at readiness; authenticated endpoint refuses expired downloads immediately, and existing orphan cleanup removes unreferenced objects on its scheduled sweep after the grace period. Abandoned RUNNING jobs become FAILED after 30 minutes. Failed/expired metadata is retained briefly for troubleshooting. Limits: 100,000 metadata rows, 16 Mi characters metadata, 512 MiB attachment bytes, 600 MiB ZIP; oversized packages fail rather than omit content. The cooperative generation deadline is 10 minutes (not a hard timeout on a blocked storage request). No new dependencies. Worker dispatch can be disabled for tests with `app.handover.worker-enabled=false`.

No GitHub webhook or iCal implementation exists in the inspected source revision. Their future inbound writes must use the same project-active gate; feeds must check ACTIVE. No speculative external integration was added. Previously queued email is a known limitation. Live Windows/S3, concurrency stress, full Maven and frontend browser checks remain to be executed on the actual environment; the provided integration test uses real PostgreSQL and the real worker path. Do not infer full test success from syntax or patch replay checks.
