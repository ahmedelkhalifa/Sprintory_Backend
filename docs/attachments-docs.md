# Task attachments

Upload files with multipart form data, as named in the API reference. VIEW_WORK reads/list/download; EDIT_TASKS permits upload; deletion requires the uploader with EDIT_TASKS or MODERATE_COMMENTS, and a writable project. The backend validates every file, including size and MIME/content detection, before using shared attachment storage; limit five files/request and 20 MiB/file. Multipart caps are 20 MB file/101 MB request, so configure proxy limits accordingly.

Files are stored under server-generated storage keys, separate from the original display filename. Images can be optimized to WebP; stored size/type reflect actual bytes, not the original claimed type. Safe inline preview is restricted to supported images and uses security headers; otherwise download as an attachment. Use authenticated routes and do not expose keys or object-store URLs. A task may also show an attachment referencing an existing project file; that is a link, not an independent upload.

Deletion is soft and physical cleanup is delayed (default 30 days), with shared storage and orphan handling. File byte operations need compensation/cleanup for rollback; do not move external upload work into an AI proposal dry run. Test invalid MIME, file-size failures, traversal-resistant filename handling, cross-project IDs and deletion.

## Implementation reference

- REST: [Attachments](reference/api/attachments.md).
- [attachment DTOs and enums](reference/dto/attachment.md).
- [AttachmentService](../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java).
- [FileUploads](../src/main/java/team/sprintory_backend/attachment/services/FileUploads.java).
- [FileTypeDetector](../src/main/java/team/sprintory_backend/attachment/services/FileTypeDetector.java).
- [ImageOptimizer](../src/main/java/team/sprintory_backend/attachment/services/ImageOptimizer.java).
- [AttachmentCleanupJob](../src/main/java/team/sprintory_backend/attachment/services/AttachmentCleanupJob.java).
- [AttachmentController](../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java).
- Related: [project-files-docs](project-files-docs.md), [images-docs](images-docs.md), [s3-storage-docs](s3-storage-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
