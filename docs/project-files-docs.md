# Project files and reusable links

Project files (V34) are uploaded to the whole project, not initially to an individual task. A file can be linked to tasks (including work in sprints) without duplicating its bytes or storage key; the task attachments list includes its derived link. The service validates live same-project targets. AttachProjectFileRequest takes exactly one of sprintId (planned/active, all current top-level sprint tasks) or taskIds (1–100 chosen tasks); this creates links to tasks, not to the sprint itself. Repeating an attachment skips already-linked tasks and returns attached/skipped counts. List is searchable/paged; metadata updates rename or describe the file using the validated request. Downloads/previews remain authenticated.

VIEW_WORK reads, EDIT_TASKS permits upload and attaching/detaching in a writable project; metadata updates and deletion require uploader with EDIT_TASKS or MODERATE_COMMENTS. Attach/detach uses the domain link methods, not a copy of the object. Detaching from one task must not delete project-wide bytes; deleting the underlying project file removes every association, records history for live linked tasks and audit for the deletion, and retains soft-deletion metadata for cleanup. Linked files are not direct task uploads.

Slack file sync hooks into new project file uploads/deletion in the same transaction; it is opt-in and outbound only. It does not backfill old files or sync task attachments, logos or avatar uploads. See storage documentation for local/S3 configuration and cleanup behavior.

## Implementation reference

- REST: [Project files](reference/api/project-files.md), [Attachments](reference/api/attachments.md).
- [attachment DTOs and enums](reference/dto/attachment.md).
- [AttachmentService](../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java).
- [ProjectFileRepository](../src/main/java/team/sprintory_backend/attachment/repositories/ProjectFileRepository.java).
- [TaskProjectFileRepository](../src/main/java/team/sprintory_backend/attachment/repositories/TaskProjectFileRepository.java).
- [ProjectFileController](../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java).
- [AttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/AttachmentStorage.java).
- Related: [attachments-docs](attachments-docs.md), [images-docs](images-docs.md), [slack-docs](slack-docs.md), [s3-storage-docs](s3-storage-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
