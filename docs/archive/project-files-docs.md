# Sprintory — Project files API contract (R25)

**Status:** backend implemented 15 Dec 2026; tests and the run against PostgreSQL still open. See [§9 Implementation status](#9-implementation-status).
**Applies to:** backend `/api/v1/projects/{projectId}/files` and `/api/v1/project-files/{fileId}/**`, and the task attachments list ([attachments-docs.md §3.3](./attachments-docs.md#33-list-a-tasks-attachments)).
**Related:** [Task attachments](./attachments-docs.md) (file types, compression, download headers, storage), [Tasks](./tasks-docs.md) (subtasks, delete and restore), [Sprints](./sprints-docs.md), [Task history](./task-history-docs.md), [Audit log](./audit-log-docs.md), [Roles and permissions](./roles-docs.md), [API and Git Conventions](./api-conventions.md) (error shape §4, private projects §5), [Requirements](./requirements.md) R25, R38.

This document is the single reference for project files. If the code and this file disagree, fix one of them in the same PR.

---

## 1. Overview

From feedback: *files can be added to a project, and each task can then attach such a file without uploading it again; a file can also be attached to a whole sprint at once.*

- **A project file belongs to the project.** It is listed on the project's **Files** tab, with a name, an optional description, a type, a size, an uploader and a time.
- **The same files are allowed as for task attachments**, checked the same way: type read from the content, extension must match, 20 MB per file, 5 files per upload, images compressed to WebP ([attachments-docs.md §3.1–3.2](./attachments-docs.md#31-upload-files-to-a-task)). There is no total limit per project.
- **Reuse on tasks.** A project file can be **attached to tasks**: to one task, to several chosen tasks, or to every task of a sprint. Nothing is uploaded again; the task shows the project file in its normal attachments list, marked as a project file (§3.9).
- **Attaching to a sprint is one-time.** It attaches the file to the sprint's top-level tasks as they are at that moment. Tasks added to the sprint later do not get it, and each task can detach it on its own.
- **Detaching only removes the file from that task.** The project file stays on the Files tab.
- **Deleting a project file removes it everywhere**: from the Files tab and from every task it was attached to. The delete is written to the audit log.
- **Rename and description** can be changed after upload. The file's content and type never change; to replace a file, delete it and upload the new one.
- **Downloads only through the backend**, with a permission check on every request, with the same safe headers as task attachments. No public links.
- **Projects are private.** Someone who cannot see the project gets `404`, also when they guess a file id.
- **Read-only states.** In a completed or archived project, or an archived workspace, files can be listed and downloaded; every change answers `409`.

### Who can do what

| Action | Not in the workspace, or not in the project | Workspace admin, not in the project | Viewer | Member/Developer, Scrum Master, Product Owner | Project Manager |
| --- | --- | --- | --- | --- | --- |
| List, download, see which tasks use a file | 404 | 403 | allowed | allowed | allowed |
| Upload | 404 | 403 | 403 | allowed | allowed |
| Rename / describe / delete **own** file | 404 | 403 | 403 | allowed | allowed |
| Rename / describe / delete someone else's file | 404 | 403 | 403 | 403 | allowed |
| Attach to tasks or a sprint, detach from a task | 404 | 403 | 403 | allowed | allowed |

- Reading needs `VIEW_WORK`. Uploading, attaching and detaching need `EDIT_TASKS`. Changing or deleting one's own file needs `EDIT_TASKS`; anyone's needs `MODERATE_COMMENTS`, which only the Project Manager holds ([roles-docs.md §2](./roles-docs.md#2-permission-matrix)). No new permissions.
- A workspace admin who is not a project member gets `403` everywhere here, exactly as for task attachments: they can see the project exists, but project files are project work (`VIEW_WORK`).
- Someone who left the project, or became a Viewer, keeps their files under their name; only the Project Manager can change or delete them then.

---

## 2. Endpoints at a glance

Bodies are JSON in `camelCase`, except the upload, which is `multipart/form-data`.

| # | Method | Path | Request | Success | Permission |
| --- | --- | --- | --- | --- | --- |
| 3.1 | GET | `/api/v1/projects/{projectId}/files` | query `q`, `order`, `page`, `size` | `200` + `PageResponse<ProjectFileResponse>` | `VIEW_WORK` |
| 3.2 | POST | `/api/v1/projects/{projectId}/files` | multipart, part `files` (1–5) | `201` + `ProjectFileResponse[]` | `EDIT_TASKS` |
| 3.3 | PATCH | `/api/v1/project-files/{fileId}` | `UpdateProjectFileRequest` | `200` + `ProjectFileResponse` | uploader with `EDIT_TASKS`, or `MODERATE_COMMENTS` |
| 3.4 | DELETE | `/api/v1/project-files/{fileId}` | none | `204` | uploader with `EDIT_TASKS`, or `MODERATE_COMMENTS` |
| 3.5 | GET | `/api/v1/project-files/{fileId}` | none | `200` + the file, as a download | `VIEW_WORK` |
| 3.5 | GET | `/api/v1/project-files/{fileId}/preview` | none | `200` + the image, shown inline | `VIEW_WORK`, images only |
| 3.6 | GET | `/api/v1/project-files/{fileId}/tasks` | none | `200` + `ProjectFileTask[]` | `VIEW_WORK` |
| 3.7 | POST | `/api/v1/project-files/{fileId}/tasks` | `AttachProjectFileRequest` | `200` + `AttachProjectFileResponse` | `EDIT_TASKS` |
| 3.8 | DELETE | `/api/v1/project-files/{fileId}/tasks/{taskId}` | none | `204` | `EDIT_TASKS` |
| 3.9 | GET | `/api/v1/projects/{projectId}/tasks/{taskId}/attachments` | none | `200` + `AttachmentResponse[]`, now with project files | `VIEW_WORK` |

The `/api/v1/project-files/{fileId}` paths find the project through the file and check access there.

### Bodies

```jsonc
// ProjectFileResponse
{
  "id": 41,
  "fileName": "Brand guidelines.pdf",            // display only, never a path
  "description": "Colours, logo and fonts",      // plain text, null when none
  "contentType": "application/pdf",              // detected from the content
  "sizeBytes": 2097152,                          // the stored size, after compression
  "image": false,                                // png, jpeg, gif or webp: a preview is available
  "uploader": { "id": 7, "name": "Ada Lovelace" },   // null if the user account no longer exists
  "uploadedAt": "2026-12-15T10:20:00Z",
  "downloadUrl": "/api/v1/project-files/41",
  "previewUrl": null,                            // "/api/v1/project-files/41/preview" for images
  "attachedTaskCount": 3,                        // live tasks this file is attached to
  "canEdit": true                                // caller may rename, describe and delete it
}

// UpdateProjectFileRequest: every field optional; absent = unchanged
{ "fileName": "Brand guidelines 2027", "description": "Final version", "clearDescription": false }

// ProjectFileTask
{ "id": 230, "key": "MOB-42", "title": "Login page", "parentTaskId": null }

// AttachProjectFileRequest: exactly one of the two
{ "sprintId": 12 }
{ "taskIds": [230, 231, 245] }

// AttachProjectFileResponse
{ "attached": 2, "alreadyAttached": 1 }
```

- `downloadUrl` and `previewUrl` are **paths**; put the API base URL in front of them.
- **`fileName` and `description` are user input.** Render them as text, never as HTML.
- `canEdit` shows or hides Rename, Edit description and Delete. The backend checks again on every request.

---

## 3. Endpoints in detail

### 3.1 List the project's files

`GET /api/v1/projects/{projectId}/files?q=&order=NEWEST&page=0&size=20`

- **Who:** members with `VIEW_WORK`. Read-only projects and archived workspaces: allowed.
- **Query:**

  | Parameter | Meaning |
  | --- | --- |
  | `q` | Optional. Only files whose name contains it, ignoring case. Trimmed; blank means no filter |
  | `order` | `NEWEST` (default: `uploadedAt` newest first), `NAME` (A–Z, ignoring case), `SIZE` (largest first); ties by `id` |
  | `page`, `size` | 0-based page; `size` defaults to 20, at most 100 |

  Spring's `?sort=` is ignored, as everywhere else; use `order`. An unknown `order` gives `400`.
- **Response `200`:** `PageResponse<ProjectFileResponse>` (`content`, `page`, `size`, `totalElements`, `totalPages`). Deleted files are never included.
- **Errors:** `400` bad `order`; `401`; `403` (a workspace admin not in the project); `404` "Project not found.".

### 3.2 Upload files to the project

`POST /api/v1/projects/{projectId}/files`

- **Who:** members with `EDIT_TASKS`. The project must be active and the workspace not archived.
- **Request:** `multipart/form-data` with one to five parts named `files`, exactly as a task upload ([attachments-docs.md §3.1](./attachments-docs.md#31-upload-files-to-a-task)). A description is added afterwards (3.3).
- **Rules:** the same as task attachments: allow-list, content must match the extension, 20 MB per file, 5 per request, **all or nothing**, file name cleaned for display, images compressed (the name then ends in `.webp`).
- **Side effects:** none. The Files tab shows uploader and time; nobody is notified and no audit entry is written.
- **Response `201`:** the new files as `ProjectFileResponse[]`, in the order they were sent (`attachedTaskCount: 0`).
- **Errors:** as a task upload: `400 BAD_REQUEST` / `TOO_MANY_FILES`, `401`, `403` (a Viewer), `404` "Project not found.", `409 CONFLICT` "Project is read-only." / `409 WORKSPACE_ARCHIVED`, `413 FILE_TOO_LARGE`, `415 FILE_TYPE_NOT_ALLOWED`.

**Slack (R28):** A new committed project-file upload also queues one asynchronous Slack file share per eligible opted-in channel, if configured. The outbox insert is in the upload transaction; Slack transport is not called by this endpoint. Deleting a project file cancels outstanding shares, but does not delete copies already shared in Slack. See [slack-docs.md §12](./slack-docs.md#12-project-file-synchronization).

### 3.3 Rename or describe a file

`PATCH /api/v1/project-files/{fileId}`

- **Who:** the uploader with `EDIT_TASKS`, or `MODERATE_COMMENTS` (the Project Manager). Project active, workspace not archived.
- **Body:** `fileName`, `description` and `clearDescription`, all optional. Setting and clearing the description together is `400`.
- **`fileName`:** cleaned like an uploaded name (last path segment, no control characters, trimmed, at most 255 characters); blank is `400`. **The extension always matches the file's type**: if the new name does not end in one of the type's extensions, it is added (`Brand guidelines 2027` → `Brand guidelines 2027.pdf`; `logo.jpeg` is kept for a JPEG). The content is never changed.
- **`description`:** plain text, trimmed, at most 500 characters; blank means none.
- **Tasks show the new name at once**; their history keeps the name the file had when it was attached or detached.
- **Response `200`:** the updated `ProjectFileResponse`. Sending the same values is fine and changes nothing.
- **Errors:** `400 VALIDATION_ERROR`; `401`; `403` (not the uploader and not the PM, or a Viewer); `404` "Project file not found."; `409 CONFLICT` / `WORKSPACE_ARCHIVED`.

### 3.4 Delete a file

`DELETE /api/v1/project-files/{fileId}`

- **Who:** the uploader with `EDIT_TASKS`, or `MODERATE_COMMENTS` (the Project Manager). Project active, workspace not archived.
- **Soft delete:** the file disappears from the Files tab and **from every task it was attached to**, and can no longer be downloaded. There is no restore; the stored file is removed by the nightly clean-up after 30 days.
- **Side effects, in one transaction:**
  - each live task it was attached to gets a `PROJECT_FILE_DETACHED` history entry with the file name and the person who deleted it;
  - one audit log entry `PROJECT_FILE_DELETED` (target: the file, by name; project: this project) ([audit-log-docs.md §4](./audit-log-docs.md)).
- **Response:** `204`. Deleting it again gives `404`.
- **Errors:** `401`; `403`; `404` "Project file not found."; `409 CONFLICT` / `WORKSPACE_ARCHIVED`.

### 3.5 Download and preview

`GET /api/v1/project-files/{fileId}` and `GET /api/v1/project-files/{fileId}/preview`

- **Who:** members with `VIEW_WORK`. Read-only projects and archived workspaces: allowed.
- **Exactly as task attachments** ([attachments-docs.md §3.4–3.5](./attachments-docs.md#34-download-an-attachment)): the download always sends `Content-Disposition: attachment`, `nosniff`, `Content-Security-Policy: default-src 'none'; sandbox` and `Cache-Control: no-store`; the preview is for images only, `inline`, cached 5 minutes.
- **Errors:** `401`; `403` (a workspace admin not in the project); `404` "Project file not found." when it is missing, deleted, not an image (preview), or the caller cannot see the project. All look the same.

### 3.6 Tasks a file is attached to

`GET /api/v1/project-files/{fileId}/tasks`

- **Who:** members with `VIEW_WORK`.
- **Response `200`:** `ProjectFileTask[]`, the live tasks and subtasks it is attached to, ordered by key number. `parentTaskId` is set for a subtask. Use it in the delete dialog ("attached to 3 tasks: MOB-42, MOB-43, MOB-50") and on a file's details.
- **Errors:** `401`; `404` "Project file not found.".

### 3.7 Attach a file to tasks or to a sprint

`POST /api/v1/project-files/{fileId}/tasks`

- **Who:** members with `EDIT_TASKS`. Project active, workspace not archived.
- **Body:** exactly one of
  - `taskIds`: 1 to 100 ids of live tasks **or subtasks** of the file's project. Attaching from a single task page sends one id.
  - `sprintId`: a sprint of the file's project that has **not ended** (`PLANNED` or `ACTIVE`). The file is attached to the sprint's **top-level** tasks as they are now (subtasks are not given their own copy; they appear with their parent).
- **Already attached** tasks are skipped and counted; the request still succeeds. Sending the same request twice is safe.
- **All or nothing:** if one id is unknown, deleted or of another project, nothing is attached.
- **Side effects:** one `PROJECT_FILE_ATTACHED` history entry per newly attached task, with the file name. Nobody is notified.
- **Response `200`:** `{ "attached": n, "alreadyAttached": m }`. An empty sprint gives `{0, 0}`.
- **Errors:**

  | Status | Code | When |
  | --- | --- | --- |
  | 400 | `VALIDATION_ERROR` | both or neither of `sprintId` / `taskIds`; an empty list or more than 100 ids; a non-positive id |
  | 400 | `BAD_REQUEST` | "Some tasks are not in this project." (unknown, deleted, or another project's task) |
  | 401 | `AUTHENTICATION_ERROR` | not logged in |
  | 403 | `ACCESS_DENIED` | a Viewer |
  | 404 | `RESOURCE_NOT_FOUND` | "Project file not found."; "Sprint not found." (unknown, or another project's sprint; Kanban projects have none) |
  | 409 | `CONFLICT` | "This sprint has ended." (completed or cancelled); "Project is read-only." |
  | 409 | `WORKSPACE_ARCHIVED` | the workspace is archived |

### 3.8 Detach a file from a task

`DELETE /api/v1/project-files/{fileId}/tasks/{taskId}`

- **Who:** members with `EDIT_TASKS`, whoever attached it. Project active, workspace not archived.
- Removes the file from that task only; the project file stays.
- **Side effects:** one `PROJECT_FILE_DETACHED` history entry on the task.
- **Response:** `204`.
- **Errors:** `401`; `403`; `404` "Project file not found." / "Task not found." / "This file is not attached to the task."; `409 CONFLICT` / `WORKSPACE_ARCHIVED`.

### 3.9 A task's attachments list now includes project files

`GET /api/v1/projects/{projectId}/tasks/{taskId}/attachments` ([attachments-docs.md §3.3](./attachments-docs.md#33-list-a-tasks-attachments)) returns the task's own uploads **and** the project files attached to it, newest first by when each was added to the task. `AttachmentResponse` gets two fields:

```jsonc
// A project file attached to the task
{
  "id": 41,                                      // the PROJECT FILE's id
  "taskId": 230,
  "source": "PROJECT",                           // new: "TASK" for the task's own uploads
  "fileName": "Brand guidelines.pdf",
  "description": "Colours, logo and fonts",      // new: always null for TASK items
  "contentType": "application/pdf",
  "sizeBytes": 2097152,
  "image": false,
  "uploader": { "id": 9, "name": "Linus Torvalds" },  // who ATTACHED it to this task
  "uploadedAt": "2026-12-15T11:00:00Z",              // when it was ATTACHED to this task
  "downloadUrl": "/api/v1/project-files/41",
  "previewUrl": null,
  "canDelete": true                              // for PROJECT items: may DETACH it (EDIT_TASKS)
}
```

- For `source: "TASK"` nothing changes (`description: null`).
- For `source: "PROJECT"`, `uploader` / `uploadedAt` describe adding it **to this task**; the file's own uploader is on the Files tab. `id` is the project file's id, so ids of the two sources can repeat: key list items by `source` + `id`.
- The delete action differs by source: `TASK` → `DELETE /api/v1/attachments/{id}`; `PROJECT` → **detach**, `DELETE /api/v1/project-files/{id}/tasks/{taskId}`.
- A deleted task hides both kinds; restoring the task brings its attached project files back (if they were not deleted meanwhile).
- A subtask's list shows only what is attached to the subtask itself.

---

## 4. Task history and audit log

| Where | Entry | When |
| --- | --- | --- |
| Task history | `PROJECT_FILE_ATTACHED`, `newValue` = file name, `refId` = project file id | 3.7, per newly attached task |
| Task history | `PROJECT_FILE_DETACHED`, `oldValue` = file name, `refId` = project file id | 3.8; and 3.4 on every live task the file was attached to |
| Audit log | `PROJECT_FILE_DELETED`, target type `PROJECT_FILE` with the file name | 3.4 |

- History lines: *"Ada Lovelace attached project file Brand guidelines.pdf"* / *"… detached project file …"*. The file name is a snapshot; never a link ([task-history-docs.md](./task-history-docs.md)).
- Upload, rename, description changes, attach and detach write **no** audit entry; only the delete does (decided 15 Dec 2026). Refused or failed actions write nothing.

---

## 5. Errors

Every error uses the shared shape from [API conventions §4](./api-conventions.md#4-standard-error-responses). Branch on `code`, not on `message`.

| Code | Status | Message | When |
| --- | --- | --- | --- |
| `VALIDATION_ERROR` | 400 | field errors | bad PATCH or attach body (3.3, 3.7) |
| `BAD_REQUEST` | 400 | e.g. "Some tasks are not in this project.", "x.pdf is empty.", unknown `order` | 3.1, 3.2, 3.7 |
| `TOO_MANY_FILES` | 400 | "You can upload at most 5 files at once." | 3.2 |
| `AUTHENTICATION_ERROR` | 401 | Authentication required. Please log in. | no valid access cookie |
| `ACCESS_DENIED` | 403 | You do not have access to this resource. | a Viewer changing anything; changing or deleting someone else's file without being the PM; a workspace admin not in the project |
| `RESOURCE_NOT_FOUND` | 404 | Project not found. / Project file not found. / Task not found. / Sprint not found. / This file is not attached to the task. | not visible, missing, deleted, or in another project |
| `CONFLICT` | 409 | Project is read-only. / This sprint has ended. | completed or archived project; bulk attach to an ended sprint |
| `WORKSPACE_ARCHIVED` | 409 | This workspace is archived. Restore it to make changes. | any change in an archived workspace |
| `FILE_TOO_LARGE` | 413 | "File too large (max 20 MB)." | 3.2 |
| `FILE_TYPE_NOT_ALLOWED` | 415 | as task attachments | 3.2 |

---

## 6. Frontend flows

### 6.1 Files tab

1. Load 3.1 when the tab opens (`order=NEWEST`). A search box sends `q` (debounced); a sort menu sends `order`; paginate with `page`.
2. Each row: type icon or image thumbnail (`previewUrl`), `fileName` (download link to `API + downloadUrl`), `description`, readable size, `uploader.name` (or "Deleted user"), `uploadedAt`, and "Used in N tasks" from `attachedTaskCount` (clicking it opens 3.6).
3. **Upload** button when the project's `permissions` contain `EDIT_TASKS` and the project is active: the same picker and browser checks as task uploads ([attachments-docs.md §5.2](./attachments-docs.md#52-uploading)). On `201`, add the returned rows on top; use the returned names (images may end in `.webp`).
4. When `canEdit`: **Rename** and **Edit description** (3.3; show the returned name, the extension may have been added) and **Delete**.
5. **Delete dialog:** when `attachedTaskCount > 0`, load 3.6 and say "This file is attached to 3 tasks (MOB-42, MOB-43, MOB-50) and will be removed from them too." Then call 3.4 and remove the row.
6. **Attach to tasks** action (with `EDIT_TASKS`): a dialog with two choices, *A sprint* (planned or active sprints of the project; Scrum only) or *Tasks* (a searchable multi-select, up to 100). Call 3.7 and show "Attached to 2 tasks (1 already had it)".
7. Read-only project or archived workspace: hide every change button; listing and downloading stay.

### 6.2 Task full view

1. The attachments section (3.9) shows both sources in one list. Mark `source: "PROJECT"` items with a "Project file" badge and show their `description` as a tooltip or second line.
2. Next to the upload button, an **Add from project files** button (with `EDIT_TASKS`) opens a picker over 3.1 (search, paginated); choosing a file calls 3.7 with `{ "taskIds": [taskId] }` and reloads the list.
3. For `PROJECT` items show **Detach** instead of Delete when `canDelete` (3.8); ask for a short confirmation ("Remove from this task? The file stays in the project files.").
4. Key items by `source` + `id`.

### 6.3 Sprint page (optional entry point)

A sprint's menu can offer **Attach a project file**: the same picker as 6.2, calling 3.7 with `{ "sprintId": … }`. Hide it for ended sprints.

---

## 7. Data model

| Table | Columns | Notes |
| --- | --- | --- |
| `project_files` | id, `project_id` (cascade), `uploader_id` (set null), `file_name`, `description`, `file_type`, `size_bytes`, `original_size_bytes`, `storage_key` (unique), `deleted_at`, `deleted_by_id`, audit columns | like `task_attachments`, but on the project; soft delete |
| `task_project_files` | `task_id` (cascade), `project_file_id` (cascade), `linked_by_id` (set null), `linked_at` | primary key (`task_id`, `project_file_id`); a row is a file attached to a task |

Both tables, the two history types and the audit action and target come from `V34__feedback_fixes_and_project_files.sql`.

**Code.** The rules live in `attachment/services/AttachmentService` next to task attachments, so both share one set of upload checks (`storeAll`, `FileUploads`) and one set of download headers; `ProjectFileController` only forwards. Entities `ProjectFile` (`@SQLRestriction`, soft delete) and `TaskProjectFile` (composite key, like `TaskWatcher`); repositories `ProjectFileRepository` and `TaskProjectFileRepository`.

- **Locks.** Every change (rename, describe, delete, attach, detach) checks `EDIT_TASKS`, then the project's lifecycle (`ProjectAccess.requireWritable`, which locks it), then locks the file's row (`ProjectFileRepository.lockById`). Order: project, then file. So a rename and a delete, or a delete and an attach, never overwrite each other or leave a link to a deleted file.
- **Deleted tasks.** `TaskProjectFileRepository` queries filter `deletedAt` themselves; a soft-deleted task keeps its rows, so a restore brings its files back.

- Files are stored like task attachments, under their random `storage_key` in the configured storage (local or S3). The nightly clean-up treats project files' keys as referenced, removes rows deleted more than 30 days ago, and then their files.
- Deleting a file deletes its link rows; deleting a project or workspace cascades.

---

## 8. Decisions

| Date | Decision |
| --- | --- |
| 15 Dec 2026 | From feedback: project-level files that tasks reuse without re-uploading, and attaching in bulk to a sprint. Same file rules and limits as task attachments (5 × 20 MB per upload, no project total). |
| 15 Dec 2026 | Permissions reuse the attachment rules: `VIEW_WORK` reads; `EDIT_TASKS` uploads, attaches and detaches; uploader or PM (`MODERATE_COMMENTS`) renames, describes and deletes. No new permission. |
| 15 Dec 2026 | Flat list with name search and three orders; no folders, no versions. |
| 15 Dec 2026 | Soft delete without restore. Deleting removes the file from every task (history line per task); the delete is audited (`PROJECT_FILE_DELETED`). Nothing else is audited or notified. |
| 15 Dec 2026 | Tasks show project files in their existing attachments list with `source`, rather than a second section. |
| 15 Dec 2026 | Attaching to a sprint is a one-time bulk action on its top-level tasks, not a sprint-level link; ended sprints are refused. The same endpoint takes up to 100 chosen tasks, which also gives Kanban projects bulk attach. |
| 15 Dec 2026 | A task upload cannot be promoted to a project file. |
| 15 Dec 2026 | A rename keeps an extension of the file's type, so a downloaded name never lies about its content. |
| 15 Dec 2026 | Own history types (`PROJECT_FILE_ATTACHED` / `DETACHED`) instead of reusing `ATTACHMENT_ADDED` / `REMOVED`, so `refId` never mixes attachment and project-file ids. |

Not included, possible later: project files in the handover export, universal search over file names.

---

## 9. Implementation status

| Part | Status |
| --- | --- |
| Contract (this file) | written 15 Dec 2026 |
| Migration (V34) | written 15 Dec 2026 |
| Models, repositories, shared upload pipeline (`FileUploads`), clean-up | done 15 Dec 2026 |
| Endpoints 3.1–3.9, Swagger group "Project files" | done 15 Dec 2026 |
| Tests (service rules, PostgreSQL over HTTP) | open |
| Frontend (Files tab, task picker, sprint entry point) | not started |
