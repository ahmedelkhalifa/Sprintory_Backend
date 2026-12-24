# Task attachments

## Overview

Files such as screenshots, documents and spreadsheets can be attached to a task or subtask, so everything needed for the work is in one place. Images can be previewed in the application, and every file can be downloaded.

A file that belongs to the whole project should be uploaded as a [project file](project-files-docs.md) instead. It can then be attached to many tasks without uploading it again.

## Who can do what

| Action | Who |
| --- | --- |
| See, preview and download attachments | Every project member |
| Upload files | Every project member except Viewers |
| Delete an attachment | The person who uploaded it, or a Project Manager |

## How it works

### Uploading

1. The client sends up to 5 files in one request.
2. The server checks the number, the sizes and the real type of every file.
3. Images are made smaller where possible.
4. If all files are accepted, they are stored. If one is refused, none are stored.

The type is read from the content of the file, not from its name. A program that was renamed to `photo.png` is refused.

### Images

PNG, JPEG and WebP images are saved as WebP when that makes them smaller. Very large images are reduced to 2,560 pixels on the longest side. Hidden information such as the location of a photo is removed when an image is converted. GIF files are kept as they are.

### The list

The list of a task's attachments shows the newest first. It contains files uploaded to the task and project files attached to it. The `source` field tells them apart: `TASK` or `PROJECT`.

### Deleting

A deleted attachment disappears at once, and the task history records it. The stored file is removed after 30 days. Attachments cannot be restored. Deleting a task hides its attachments, and restoring the task brings them back.

## Rules and limits

| Rule | Value |
| --- | --- |
| Files in one upload | 5 |
| Size of one file | 20 MB |
| Documents | PDF, Word (`docx`), Excel (`xlsx`), PowerPoint (`pptx`), `txt`, `md`, `csv` |
| Images | `png`, `jpg`, `jpeg`, `gif`, `webp` |
| Archives | `zip` |

- HTML, SVG, programs, Office files with macros and old Office formats are not accepted.
- Files cannot be added or deleted in a completed or archived project, or in an archived workspace. They can still be downloaded.
- There are no versions of a file and no virus scan.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/projects/{projectId}/tasks/{taskId}/attachments` | Upload files |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}/attachments` | List the attachments of a task |
| `GET /api/v1/attachments/{attachmentId}` | Download a file |
| `GET /api/v1/attachments/{attachmentId}/preview` | Show an image in the page |
| `DELETE /api/v1/attachments/{attachmentId}` | Delete an attachment |

Example: upload two files. Each part of the form is named `files`.

```http
POST /api/v1/projects/12/tasks/340/attachments
Content-Type: multipart/form-data; boundary=X

--X
Content-Disposition: form-data; name="files"; filename="login.png"
Content-Type: image/png

(content of the first file)
--X
Content-Disposition: form-data; name="files"; filename="notes.pdf"
Content-Type: application/pdf

(content of the second file)
--X--
```

All attachment endpoints and fields are in the [attachments reference](reference/api/attachments.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | No file was sent, or a file is empty |
| 400 | `TOO_MANY_FILES` | More than 5 files were sent |
| 403 | `ACCESS_DENIED` | You may not upload, or the file is not yours to delete |
| 404 | `RESOURCE_NOT_FOUND` | The task or attachment does not exist, or you cannot see it |
| 409 | `CONFLICT` | The project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |
| 413 | `FILE_TOO_LARGE` | A file is larger than 20 MB |
| 415 | `FILE_TYPE_NOT_ALLOWED` | The type is not accepted, or the name does not match the content |

## For developers

- **Where the rules are:** [AttachmentService](../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java) for permissions and the upload, [FileTypeDetector](../src/main/java/team/sprintory_backend/attachment/services/FileTypeDetector.java) for types and [ImageOptimizer](../src/main/java/team/sprintory_backend/attachment/services/ImageOptimizer.java) for images.
- **Storing a file:** every feature that stores files uses [FileUploads](../src/main/java/team/sprintory_backend/attachment/services/FileUploads.java). It also deletes the stored files if the transaction fails.
- **File names:** the original name is only shown to people. On disk or in S3, a file has a random name.
- **Clean-up:** [AttachmentCleanupJob](../src/main/java/team/sprintory_backend/attachment/services/AttachmentCleanupJob.java) runs every night and deletes stored files that no table refers to. A new table with a storage key must be added to `TaskAttachmentRepository.findAllStorageKeys`, or its files will be deleted.
- **Safe downloads:** files are sent as downloads with strict security headers. Only image previews are shown inside the page.
- **Size limits** exist twice: in `AttachmentService` and in the Spring multipart settings. Change them together, and check the limit of the proxy as well.
- **Fields:** see the [attachment DTOs](reference/dto/attachment.md).

**Related guides:** [Project files](project-files-docs.md) · [Avatars and logos](images-docs.md) · [File storage](s3-storage-docs.md) · [Tasks](tasks-docs.md)
