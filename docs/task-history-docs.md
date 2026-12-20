# Sprintory — Task history API contract (R10, PMP-26)

**Status:** backend implemented and tested, including against PostgreSQL (PMP-133, branch `features/comments_history`, 5 Nov 2026). It replaces the status-only history of PMP-125, and covers the subtasks and restore of PMP-131/PMP-132 (Damir, branch `features/task-restore-subtasks`, which merges first). See [§9 Implementation status](#9-implementation-status).
**Applies to:** backend `GET /api/v1/projects/{projectId}/tasks/{taskId}/history`, and every action that writes an entry (§3).
**Related:** [Tasks](./tasks-docs.md), [Comments](./comments-docs.md), [Board configuration](./board-docs.md) (column delete moves tasks), [Audit log](./audit-log-docs.md) (the workspace-level log, a different thing), [Roles and permissions](./roles-docs.md), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Requirements](./requirements.md) R10.

This document is the single reference for a task's activity history. The backend implements it, the frontend (PMP-134, Amir) builds the "History" tab of the task view against it, and acceptance testing (PMP-135, Aliaksandr) checks it. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

- **A read-only, chronological feed per task.** It shows what changed, who changed it and when: the task's creation, every field change (old → new), status moves, assignee changes, deleted comments, subtasks added or removed, and restoring the task after a delete.
- **Subtasks have their own feed.** A subtask (PMP-132) is a task with its own key, so it has its own history (created, title, status, assignee, time estimate, restored). Its parent's feed shows only that a subtask was added or removed.
- **Entries can never be edited or deleted.** There is no endpoint for it, for anyone, not even a Project Manager or workspace admin. The entity is immutable in code.
- **Comment text is not copied** into history. Comments have their own section ([comments-docs.md](./comments-docs.md)). History only says that a comment was deleted, and by whom.
- **Description changes are recorded without text**: "changed the description". Descriptions are long rich text, and the current one is on the task.
- **Values are snapshots.** Names of people, columns and subtasks are stored as they were at the time, so a later rename does not change the past.
- **Only real changes are recorded.** Saving a field with the value it already has writes nothing.
- **Not the audit log.** The audit log ([audit-log-docs.md](./audit-log-docs.md)) is the workspace admins' log of key actions, and for tasks it logs only delete and restore. Everything else about a task is here.
- **Projects are private.** A non-member asking for a task's history by id gets `404` (R04).

### Who can do what

| Action | Not in the workspace, or not in the project | Workspace admin, not in the project | Viewer | Every other project role |
| --- | --- | --- | --- | --- |
| Read a task's history | 404 | 403 | allowed | allowed |
| Edit or delete an entry | no endpoint | no endpoint | no endpoint | no endpoint |

Reading needs `VIEW_WORK`.

---

## 2. Endpoint

`GET /api/v1/projects/{projectId}/tasks/{taskId}/history?order=&page=&size=`

- **Who:** members with `VIEW_WORK`, Viewers included. Archived workspace: allowed.
- **Order** (`?order=`, ignoring case), like the task list's `order` ([tasks-docs.md §3.2](./tasks-docs.md#32-list-and-search-a-projects-tasks)):

  | `order` | Entries |
  | --- | --- |
  | `newest` (default) | the latest first: `occurredAt` descending, then `id` descending |
  | `oldest` | as they happened: `occurredAt`, then `id` |

  Both end with the id, so entries written in the same moment keep their place and pages never overlap. Any other value is `400`. `?sort=` is ignored; use `order`.
- **Paging** as everywhere ([workspaces-docs.md, Pagination and search](./workspaces-docs.md#pagination-and-search)): `page` 0-based, `size` default 20, at most 100.
- **Response `200`:** `PageResponse<TaskHistoryEntryResponse>`, here in the default order (newest first):

  ```jsonc
  {
    "content": [
      { "id": 503, "type": "COMMENT_DELETED", "field": null, "oldValue": null, "newValue": null, "refId": 77,
        "actor": { "id": 7, "name": "Ada Lovelace" }, "occurredAt": "2026-11-05T10:02:13Z" },
      { "id": 502, "type": "FIELD_CHANGED", "field": "STATUS", "oldValue": "To Do", "newValue": "In Progress", "refId": null,
        "actor": { "id": 31, "name": "Damir Gabaidullin" }, "occurredAt": "2026-11-05T09:13:02Z" },
      { "id": 501, "type": "FIELD_CHANGED", "field": "PRIORITY", "oldValue": "LOW", "newValue": "HIGH", "refId": null,
        "actor": { "id": 31, "name": "Damir Gabaidullin" }, "occurredAt": "2026-11-05T09:12:44Z" },
      { "id": 500, "type": "CREATED", "field": null, "oldValue": null, "newValue": null, "refId": null,
        "actor": { "id": 7, "name": "Ada Lovelace" }, "occurredAt": "2026-11-05T09:00:00Z" }
    ],
    "page": 0, "size": 20, "totalElements": 4, "totalPages": 1
  }
  ```

- **`source`** (since 20 Dec 2026, PMP-200; left out of the example above): every entry also has `"source": null` or `"source": "ASSISTANT"`. `ASSISTANT` means the change was made by applying one of the assistant's proposals ([ai-docs.md §15.7](./ai-docs.md#157-via-assistant)). The actor is the person who applied it; show "via assistant" next to the time.

- **Errors:**

  | Status | Code | When |
  | --- | --- | --- |
  | 400 | `BAD_REQUEST` "Invalid 'order': use newest or oldest." | any other `order` |
  | 401 | `AUTHENTICATION_ERROR` | not logged in |
  | 403 | `ACCESS_DENIED` | a workspace admin who is not in the project |
  | 404 | `RESOURCE_NOT_FOUND` "Project not found." | the project does not exist or the caller cannot see it |
  | 404 | `RESOURCE_NOT_FOUND` "Task not found." | missing, deleted, or another project's task |

**Changed on 7 Nov 2026.** The default order is now newest first; it was oldest first. Pass `?order=oldest` for the old order.

**Changed on 4 Nov 2026.** Until then this endpoint returned a plain array of status moves (`fromColumnId`, `fromColumnName`, `toColumnId`, `toColumnName`, `actorId`, `changedAt`). Those moves are kept and now appear as `FIELD_CHANGED` / `STATUS` entries, with the column names but no column ids.

---

## 3. Entry catalogue

### 3.1 Types

| `type` | Written when | `field` | `oldValue` → `newValue` | `refId` |
| --- | --- | --- | --- | --- |
| `CREATED` | the task or subtask is created | `null` | `null` → `null` | `null` |
| `FIELD_CHANGED` | a field of the task or subtask changes (3.2) | the field | the old and new value (3.2) | `null` |
| `COMMENT_DELETED` | a comment of the task is deleted, by its author or by the Project Manager | `null` | `null` → `null` (the text is never copied) | the comment id |
| `SUBTASK_ADDED` | on the **parent**: a subtask is created under it, or a subtask deleted on its own is restored | `null` | `null` → the subtask's key and title, e.g. `MOB-57 Write tests` | the subtask id |
| `SUBTASK_REMOVED` | on the **parent**: one of its subtasks is deleted on its own | `null` | the subtask's key and title → `null` | the subtask id |
| `RESTORED` | the task or subtask is restored after a delete (PMP-131, `POST …/restore`) | `null` | `null` → `null` | `null` |
| `ATTACHMENT_ADDED` | a file is attached to the task or subtask, one entry per file ([attachments-docs.md §3.1](./attachments-docs.md#31-upload-files-to-a-task)) | `null` | `null` → the stored file name, e.g. `login-flow.webp` | the attachment id |
| `ATTACHMENT_REMOVED` | an attachment is deleted, by its uploader or by the Project Manager ([attachments-docs.md §3.6](./attachments-docs.md#36-delete-an-attachment)) | `null` | the file name → `null` | the attachment id |
| `SPRINT_SCOPE_CHANGED` | a task is added to / removed from an ACTIVE sprint, including delete/restore | `null` | old sprint name → new sprint name; either may be `null` for backlog | the sprint id |
| `CARRIED_OVER` | an unfinished top-level task leaves a sprint that is closed or cancelled (PMP-41); one entry on the parent, its subtasks move with it | `null` | the ended sprint's name → the destination sprint's name, or `null` for the backlog | the ended (source) sprint's id |
| `TIME_ENTRY_ADDED` | own work log created | `null` | `null` → duration and work date | time entry id |
| `TIME_ENTRY_CHANGED` | own work log edited | `null` | old → new duration and work date; suffix ` (note changed)` if applicable | time entry id |
| `TIME_ENTRY_DELETED` | own work log soft-deleted | `null` | duration and work date → `null` | time entry id |
| `PROJECT_FILE_ATTACHED` | a project file is attached to the task or subtask, alone or in a bulk attach to a sprint ([project-files-docs.md §3.7](./project-files-docs.md#37-attach-a-file-to-tasks-or-to-a-sprint)) | `null` | `null` → the file name | the project file id |
| `PROJECT_FILE_DETACHED` | a project file is detached from the task, or deleted while attached to it (one entry per live task) ([project-files-docs.md §3.4, §3.8](./project-files-docs.md#38-detach-a-file-from-a-task)) | `null` | the file name → `null` | the project file id |

Time-entry notes are private and never copied into history. See [time-logging-docs.md](./time-logging-docs.md).

`actor` is always the person who did it. `actor.id` can belong to someone who has since left; `actor.name` is the name they had at the time.

**Exception: moves by GitHub** (R28, PMP-58). When a merged pull request moves a task to Done ([integrations-docs.md §4.5](./integrations-docs.md#45-auto-move-on-merge)), the `STATUS` entry's actor is `{ "id": <assignee id>, "name": "GitHub (PR #12) - Damir Gabaidullin" }` when the task has an assignee, and `{ "id": null, "name": "GitHub (PR #12)" }` when it has none. **`actor.id` can therefore be `null`** (since V31); show a GitHub icon instead of an avatar then.

**Deleting and restoring a parent.** Deleting a parent also deletes its live subtasks, and every one of them disappears with it, so no entry is written: a deleted task's history cannot be read. Restoring the parent writes **one** `RESTORED` entry on the parent. The subtasks that come back with it get no entry of their own; the parent's entry covers them.

### 3.2 Fields

| `field` | Changed by | Value format | Example |
| --- | --- | --- | --- |
| `TITLE` | task edit, subtask edit | the title | `Login fails` → `Login fails on Safari` |
| `TYPE` | task edit | the enum value | `TASK` → `BUG` |
| `PRIORITY` | task edit | the enum value | `LOW` → `HIGH` |
| `STATUS` | task or subtask edit with `statusId`, a drag across columns, or deleting a board column that held the task or subtask | the column names | `To Do` → `In Progress` |
| `ASSIGNEE` | task or subtask edit with `assigneeId` or `clearAssignee` | the person's first and last name; `null` = unassigned | `null` → `Ada Lovelace` |
| `ESTIMATE` | task edit with `estimate` or `clearEstimate` (story points, top-level tasks only) | the number; `null` = not estimated | `3` → `5` |
| `ESTIMATE_MINUTES` | subtask edit with `estimateMinutes` or `clearEstimateMinutes` (time estimate, subtasks only) | the number of minutes; `null` = not estimated | `60` → `90` |
| `LABELS` | task or subtask edit with `labels` | the labels sorted and joined with `, `; `null` = none | `backend` → `backend, R09` |
| `DESCRIPTION` | task or subtask edit with `description` or `clearDescription` | always `null` → `null`: the entry means "changed the description" | |
| `START_DATE` | task creation with dates, task date edit or `clearDates` | ISO calendar date or `null` | `2026-11-10` → `2026-11-11` |
| `DUE_DATE` | task creation with dates, task date edit or `clearDates` | ISO calendar date or `null` | `2026-11-12` → `2026-11-13` |
| `MILESTONE` | linking or unlinking a top-level task (`PUT /tasks/{taskId}/milestone`, "Add tasks"), or deleting its milestone (PMP-46, [milestones-docs.md §6](./milestones-docs.md#6-task-history-and-audit-log)) | the milestone's name at the time; `null` = none | `null` → `Beta release` |

- "Task edit" is `PATCH …/tasks/{taskId}`. "Subtask edit" is `PATCH …/tasks/{parentId}/subtasks/{subtaskId}`; that entry goes to the **subtask's** own history.
- One edit that changes several fields writes **one entry per field**, all with the same `occurredAt`.
- **Not recorded:**
  - reordering inside a column or in the backlog
  - a save that changes nothing
  - posting or editing a comment
  - watching
  - unassigning someone because they left the project (a bulk cleanup, not a person's action)
  - the task's own deletion: its history is hidden with it
- Enum values are sent as stored (`HIGH`), so the frontend shows its own labels.

### 3.3 Later types

Planned by later stories; each adds its `type` with a migration (§6):
- none pending for sprints: `SPRINT_SCOPE_CHANGED` (PMP-119) and `CARRIED_OVER` (PMP-41, V16) are both written by `TaskStatusHistoryService`.

`ATTACHMENT_ADDED` and `ATTACHMENT_REMOVED` (PMP-141) are agreed in 3.1 and arrive with `V14__task_attachments.sql`.

---

## 4. Frontend flows (PMP-134)

1. The task view gets a "History" tab next to "Comments". Load `GET …/history?page=0&size=20`; the latest change comes first, and "Load more" (the next page) goes at the bottom with older entries. A toggle "Oldest first" can pass `order=oldest`; reload from page 0 when it changes.
2. Render one line per entry with the actor's name and the time:

   | Entry | Line |
   | --- | --- |
   | `CREATED` | **Ada Lovelace** created the task (or "the subtask") |
   | `FIELD_CHANGED`, `DESCRIPTION` | **Ada Lovelace** changed the description |
   | `FIELD_CHANGED`, `ASSIGNEE` | **Ada Lovelace** assigned it to Damir Gabaidullin / unassigned Damir Gabaidullin / changed the assignee from X to Y |
   | `FIELD_CHANGED`, `ESTIMATE_MINUTES` | **Ada Lovelace** changed the time estimate: 1 h → 1 h 30 min (`null` shows as "None") |
   | `FIELD_CHANGED`, other fields | **Ada Lovelace** changed the priority: Low → High (`null` shows as "None") |
   | `COMMENT_DELETED` | **Ada Lovelace** deleted a comment |
   | `SUBTASK_ADDED` / `SUBTASK_REMOVED` | **Ada Lovelace** added / removed subtask MOB-57 Write tests |
   | `RESTORED` | **Ada Lovelace** restored the task |

3. A subtask's own history uses the same endpoint with the subtask's id: `GET …/tasks/{subtaskId}/history`. Show it where the subtask is opened.
4. There are no edit or delete controls, for anyone.

---

## 5. For backend developers

Every entry is written through **`task/services/TaskStatusHistoryService`**, inside the action's own transaction, after the change succeeded. The class keeps its PMP-125 name.

| Method | Use it for |
| --- | --- |
| `record(task, fromColumn, toColumn, actor)` | a move to another column. The signature is unchanged from PMP-125; it also publishes `TaskStatusChanged` (R27). |
| `recordCreated(task, actor)` | task and subtask creation |
| `recordChange(task, field, oldValue, newValue, actor)` | any other field; it writes nothing when the two values are equal |
| `recordCommentDeleted(task, commentId, actor)` | comment deletion |
| `recordSubtaskAdded(parent, subtask, actor)` / `recordSubtaskRemoved(parent, subtask, actor)` | entries on the parent (PMP-132) |
| `recordRestored(task, actor)` | restore (PMP-131) |

Where each one is called:

| Action | Class and method | Entries |
| --- | --- | --- |
| Create a task | `TaskApiService.create` | `CREATED` |
| Edit a task | `TaskApiService.update` | `FIELD_CHANGED` per changed field; `STATUS` through `record` |
| Drag on the board | `TaskApiService.moveOnBoard` | `STATUS` through `record` |
| Delete a board column | `ProjectBoardService` | `STATUS` through `record`, for every moved task and subtask |
| Delete a subtask on its own | `TaskApiService.delete` (child branch) | `SUBTASK_REMOVED` on the parent |
| Delete a parent | `TaskApiService.delete` | none (3.1) |
| Restore | `TaskApiService.restore` | `RESTORED` on the restored task; for a subtask restored on its own, also `SUBTASK_ADDED` on its parent |
| Create a subtask | `SubtaskService.create` | `CREATED` on the subtask, `SUBTASK_ADDED` on the parent |
| Edit a subtask | `SubtaskService.update` | `FIELD_CHANGED` on the subtask; `STATUS` through `record` |
| Delete a comment | `CommentService.delete` | `COMMENT_DELETED` |

Rules:
1. **Every path that moves a task between columns calls `record`.** That includes task PATCH, subtask PATCH, the board drag, column delete, and later sprint close.
2. **Record only real changes.** Return before recording on a no-op.
3. **Never pass comment text, a description, a token or a link** as a value.
4. **A new `type` or `field`** needs a migration changing `ck_task_history_type` or `ck_task_history_field`, plus its row in §3.

---

## 6. Data model

| Table | Columns | Constraints |
| --- | --- | --- |
| `task_history` | `id`, `task_id`, `type`, `field` (nullable), `old_value` (`text`, nullable), `new_value` (`text`, nullable), `ref_id` (nullable), `actor_id`, `actor_name`, `occurred_at`, `source` (nullable, V41) | check constraints on `type`, `field` and `source`; index on (`task_id`, `occurred_at`, `id`) |

- **Foreign keys:** `task_id` → `tasks`, `ON DELETE CASCADE`. A soft-deleted task keeps its history; deleting the project or workspace removes it. `actor_id` has **no** foreign key on purpose, so entries outlive their author, as in the audit log. It is nullable since V31 (GitHub moves of unassigned tasks); `actor_name` is never null.
- **Append-only:** `TaskHistoryEntry` is `@Immutable`, and the repository offers no update or delete.
- **Migration:** `V11__task_history.sql`, which also creates the comments table ([comments-docs.md §6](./comments-docs.md#6-data-model)). `V10__subtasks.sql` is Damir's PMP-131/132 migration.
  - It creates `task_history` and copies every `task_status_history` row into it as `FIELD_CHANGED` / `STATUS`. The actor name is taken from `users`; an actor who no longer exists becomes "Deleted user".
  - Then it **drops `task_status_history`** (from V7). V7 itself is not edited.
- **Code:** `task/models/TaskHistoryEntry`, `TaskHistoryType`, `TaskHistoryField`; `task/repositories/TaskHistoryRepository`; `task/dto/TaskHistoryEntryResponse`; `task/services/TaskStatusHistoryService`.

---

## 7. What the API reveals

| Endpoint | Reveals |
| --- | --- |
| `/history` | Nothing about projects the caller cannot see: `404`, as for a missing project. Not whether a task id exists in another project: the same `404` as a missing task. |
| An entry by someone who left | Their name at the time, as for an old comment |
| `COMMENT_DELETED` | That a comment was deleted and by whom, never its text |

---

## 8. Known limitations

- **No filtering** by type, field or person. Only paging.
- **No old or new text for descriptions**, by design.
- **Status moves recorded before 4 Nov 2026 lost their column ids** in the migration; their names are kept.
- **Bulk changes are not recorded per task**: unassigning someone who left the project, or a column rename (the tasks keep their column, only its name changed).

---

## 9. Implementation status

As of 6 Nov 2026 (merged to `main`; the subtask description and label entries come from the refactoring branch `fix/refactoring`):

| Part | Status |
| --- | --- |
| This contract | Written, agreed with the backend owner |
| `V11__task_history.sql`, `TaskHistoryEntry`, repository | Done; `TaskHistoryMigrationIntegrationTest` migrates a V10 database with status moves to V11 on PostgreSQL and checks the copy and the drop |
| `TaskStatusHistoryService` writers and paginated list, `GET /history` paged | Done; `TaskStatusHistoryServiceTest` (15), `TaskIntegrationTest` and `TaskRestorationSubtasksIntegrationTest` updated. Every writer is called (rows below) |
| `?order=newest` (default) / `oldest` (`task/api/TaskHistoryOrder`) | Done 7 Nov 2026 on `fix/refactoring`; `TaskHistoryOrderTest`, `TaskStatusHistoryServiceTest`, `TaskControllerTest`, `TaskHistoryIntegrationTest` (order and paging on PostgreSQL) |
| Entries from task create and edit (via `TaskSnapshot` + `recordChanges`) | Done; `TaskApiServiceTest`, `TaskStatusHistoryServiceTest`, `TaskHistoryIntegrationTest` (5) on PostgreSQL, including priority Low → High |
| Entries from subtasks and restore (`SubtaskService`, `TaskApiService.delete/restore`) | Done; same tests. Subtask `DESCRIPTION` and `LABELS` entries since 6 Nov 2026 (`SubtaskServiceTest`, `TaskHistoryIntegrationTest`) |
| Entry from comment delete | Done; `CommentServiceTest`, `CommentIntegrationTest` |
| Unit and PostgreSQL integration tests | Done; the tests named above, all passing in `clean verify` |
| Frontend (PMP-134) and acceptance test (PMP-135) | Not started |

---

## 10. Decisions

| Date | Decision |
| --- | --- |
| 1 Nov 2026 | (PMP-125) A status change records from/to column snapshots and the actor. |
| 4 Nov 2026 | One generic `task_history` table for every kind of entry. V11 copies the PMP-125 status moves into it and drops `task_status_history`. `TaskStatusHistoryService` stays the single writer, and `record(...)` keeps its signature. |
| 4 Nov 2026 | Subtasks have their own feed; the parent only shows "subtask added / removed". Their time estimate is its own field, `ESTIMATE_MINUTES`, because it is not story points. |
| 4 Nov 2026 | Restore (PMP-131) writes `RESTORED`. Deleting a parent writes nothing for its subtasks, and restoring it writes one entry on the parent only. |
| 4 Nov 2026 | PMP-131/132 merge first; this story adds their history calls afterwards, because it owns the history (agreed in [tasks-docs.md §11.4](./tasks-docs.md#114-other-subsystems-current-boundaries)). |
| 4 Nov 2026 | A status move is a `FIELD_CHANGED` entry with field `STATUS`, like every other field. |
| 4 Nov 2026 | Description changes are recorded without text; comment text is never copied. |
| 4 Nov 2026 | Values and the actor's name are snapshots, stored as display text. `actor_id` has no foreign key. |
| 4 Nov 2026 | `GET /history` is paginated, oldest first, and carries the actor's name. |
| 7 Nov 2026 | The feed is newest first by default, and `?order=oldest` gives the old order. It uses `order`, like the task list, rather than Spring's `?sort=`, which every list in the API ignores so an unknown property cannot fail a request. Comments stay oldest first, because they read as a conversation. |
| 20 Dec 2026 | (PMP-200) Entries made by applying an assistant proposal carry `source: ASSISTANT` (V41). The actor stays the person who applied it. The writer reads the marker itself, so callers pass nothing. |

## Dependency history (PMP-45)

`DEPENDENCY_ADDED` / `DEPENDENCY_REMOVED` record one entry on each task. `refId` is the other task id; `newValue` (add) or `oldValue` (remove) is `Blocks KEY` or `Blocked by KEY`, `field` is null. Written directly by `TaskStatusHistoryService.recordDependencyAdded` / `recordDependencyRemoved` in the dependency action transaction. See [dependencies-docs.md §7](./dependencies-docs.md#7-history-and-notifications).

PMP-186 adds `RESOLUTION` to field changes for the project-completion “Won’t do” resolution.


## SPR-184 — Multiple assignees

The [multiple-assignees contract](./multiple-assignees-docs.md) supersedes single-assignee assumptions in the examples above. Legacy scalar fields remain read-compatible; new task clients use `assigneeIds`.
