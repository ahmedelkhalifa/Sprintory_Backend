# Project files

## Overview

Project files are documents that belong to the whole project, for example brand guidelines, a specification or meeting notes. They are uploaded once and can then be attached to as many tasks as needed.

This avoids several copies of the same document. When a file is renamed, the new name appears on every task that uses it.

## Who can do what

| Action | Who |
| --- | --- |
| See, preview and download files | Every project member |
| Upload files | Every project member except Viewers |
| Attach a file to tasks, or detach it | Every project member except Viewers |
| Rename, describe or delete a file | The person who uploaded it, or a Project Manager |

## How it works

### Uploading

Files are uploaded with the same rules as [task attachments](attachments-docs.md): up to 5 files at once, up to 20 MB each, with the same accepted types and the same handling of images.

### Attaching to tasks

There are two ways to attach a file:

- **To chosen tasks:** send a list of 1 to 100 task ids.
- **To a sprint:** send the id of a planned or active sprint. The file is attached to every top-level task that is in the sprint at that moment. Tasks added to the sprint later do not get it.

Tasks that already have the file are skipped. The answer says how many tasks received the file and how many already had it. The file then appears in the attachments of each task, marked as a project file.

### Detaching and deleting

Detaching removes the file from one task only. Deleting removes it from the project and from every task. Each of those tasks gets an entry in its history, and the [audit log](audit-log-docs.md) records the deletion. A deleted file cannot be restored.

### Sharing to Slack

If the project has a Slack channel with file sharing turned on, each newly uploaded project file is also copied to that channel. Everyone in the channel can then see it. This is off by default; see the [Slack guide](slack-docs.md).

## Rules and limits

- A description can have at most 500 characters.
- A file can be attached only to tasks of its own project.
- The list can be searched by name and sorted by newest, name or size.
- Files cannot be changed in a completed or archived project, or in an archived workspace. They can still be downloaded.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/files` | List the files; use `q` to search and `order` to sort |
| `POST /api/v1/projects/{projectId}/files` | Upload files |
| `GET /api/v1/project-files/{fileId}` | Download a file |
| `GET /api/v1/project-files/{fileId}/preview` | Show an image in the page |
| `PATCH /api/v1/project-files/{fileId}` | Change the name or description |
| `DELETE /api/v1/project-files/{fileId}` | Delete a file from the project and its tasks |
| `GET /api/v1/project-files/{fileId}/tasks` | List the tasks that use a file |
| `POST /api/v1/project-files/{fileId}/tasks` | Attach a file to tasks or to a sprint's tasks |
| `DELETE /api/v1/project-files/{fileId}/tasks/{taskId}` | Detach a file from one task |

Example: attach a file to two tasks. To use a sprint, send `sprintId` instead of `taskIds`.

```http
POST /api/v1/project-files/88/tasks
Content-Type: application/json

{ "taskIds": [340, 341] }
```

All project file endpoints and fields are in the [project files reference](reference/api/project-files.md).

## Common errors

Uploads can also fail with the upload errors of [task attachments](attachments-docs.md#common-errors).

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | Both or neither of `taskIds` and `sprintId` were sent, or a task is not in this project |
| 403 | `ACCESS_DENIED` | Your role does not allow this, or the file was uploaded by someone else |
| 404 | `RESOURCE_NOT_FOUND` | The file or sprint does not exist, or you cannot see it |
| 409 | `CONFLICT` | The sprint has ended, or the project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |

## For developers

- **Where the rules are:** [AttachmentService](../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java) also handles project files. The endpoints are in [ProjectFileController](../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java).
- **Attaching never copies data:** a table connects files and tasks, read through [TaskProjectFileRepository](../src/main/java/team/sprintory_backend/attachment/repositories/TaskProjectFileRepository.java).
- **Locking:** a change checks the permission, locks the state of the project and then locks the file row, so a file cannot be attached while it is being deleted.
- **Slack:** the upload and the delete add or cancel the Slack copy in the same transaction. The transfer itself happens later, in the background.
- **Fields:** see the [attachment DTOs](reference/dto/attachment.md).

**Related guides:** [Task attachments](attachments-docs.md) · [Slack](slack-docs.md) · [File storage](s3-storage-docs.md) · [Audit log](audit-log-docs.md)
