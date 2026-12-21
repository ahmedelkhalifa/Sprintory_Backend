# Task comments

Task comments are stored as sanitized TipTap documents. VIEW_WORK and same-project task access permit reading; COMMENT permits posting and editing one's own live comment. MODERATE_COMMENTS permits deleting other authors' comments, not editing them. All changes require a writable project/workspace. Deletion retains tombstone metadata while removing the body; read the response's deleted field rather than interpreting an empty document as a live comment.

A comment's server-built author identity and timestamps are authoritative. Validation normalizes rich text and checks new mention targets before persisting. A new task comment and an edit introducing new mentions publish the corresponding domain event; watchers/mentions are resolved in notification listeners. A client cannot supply an author ID to impersonate someone.

Do not store raw HTML, unvalidated links or external embedded content. Comment/history display is separate from the workspace audit log. Test edits by another user, moderation, deleted comments, non-members, mentions after membership changes and read-only state.

## Implementation reference

- REST: [Comments](reference/api/comments.md).
- [comment DTOs and enums](reference/dto/comment.md).
- [CommentService](../src/main/java/team/sprintory_backend/comment/services/CommentService.java).
- [RichTextParser](../src/main/java/team/sprintory_backend/common/richtext/RichTextParser.java).
- [MentionService](../src/main/java/team/sprintory_backend/mention/services/MentionService.java).
- Related: [mentions-docs](mentions-docs.md), [notifications-docs](notifications-docs.md), [task-history-docs](task-history-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
