# Avatars and logos

The image endpoints handle the authenticated user's avatar, project logo and workspace logo. Users read their own avatar or those of people sharing a workspace; project logo writes need EDIT_SETTINGS; workspace logo writes need active workspace admin. Reads check the related entity's visibility.

Upload limit is 5 MiB. ImageService validates and optimizes image bytes to a maximum 512-pixel side; the same storage abstraction persists the result. Server-generated storage keys stay private. Updating/replacing or removing the reference uses the service's cleanup behavior; client caches should refresh when image URLs or versions change. Non-image input and oversized files are rejected. No raw image data is stored as data URLs in normal entity JSON.

These images are independent of project file sync and task attachments. Do not add them to Slack file queues or treat them as publicly accessible just because they are avatars/logos.

## Implementation reference

- REST: [Avatars and logos](reference/api/avatars-and-logos.md).
- [attachment DTOs and enums](reference/dto/attachment.md).
- [ImageService](../src/main/java/team/sprintory_backend/attachment/services/ImageService.java).
- [ImageController](../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java).
- [ImageOptimizer](../src/main/java/team/sprintory_backend/attachment/services/ImageOptimizer.java).
- Related: [attachments-docs](attachments-docs.md), [project-files-docs](project-files-docs.md), [s3-storage-docs](s3-storage-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
