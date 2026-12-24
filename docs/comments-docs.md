# Comments

## Overview

Comments let a team discuss a task on the task itself, so the discussion stays next to the work. Every task and every subtask has its own list of comments.

A comment is formatted text. It can contain lists, tables, code and links, and it can mention a person or a whole team. People who follow the task are told about new comments.

## Who can do what

| Action | Who |
| --- | --- |
| Read comments | Every project member |
| Write a comment | Every project member except Viewers |
| Edit a comment | Only its author, and only while they can still write comments |
| Delete your own comment | Its author |
| Delete someone else's comment | Project Manager |

Nobody can edit another person's comment, not even a Project Manager.

## How it works

### Writing and editing

Comments are listed oldest first, like a conversation. When a comment is edited, it shows the time of the last edit. Saving the same text again is not an edit.

### Deleting

A deleted comment stays in the list as a "Comment deleted" placeholder, so the conversation still makes sense. Its text is no longer returned to anyone. The deletion is also written to the [task history](task-history-docs.md). A deleted comment cannot be restored.

### Who is told

| Event | Who gets a notification |
| --- | --- |
| New comment | Everyone who watches the task, except the author |
| New comment that mentions someone | The mentioned people get a "mentioned" notification instead of the ordinary one |
| Edited comment | Only people who are mentioned in it for the first time |

Writing a comment also makes the author a watcher of the task.

## Rules and limits

- A comment can have at most 10,000 characters and cannot be empty.
- The text must follow the shared [rich text rules](mentions-docs.md). HTML is never stored.
- Only members of the project can be mentioned.
- Comments cannot be changed in a completed or archived project, or in an archived workspace. They can still be read.
- Comments have no replies, reactions or files of their own. Files belong to the task, as [attachments](attachments-docs.md).
- The list does not update live. Reload it to see new comments.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/tasks/{taskId}/comments` | List the comments, oldest first |
| `POST /api/v1/projects/{projectId}/tasks/{taskId}/comments` | Write a comment |
| `PATCH /api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}` | Edit your own comment |
| `DELETE /api/v1/projects/{projectId}/tasks/{taskId}/comments/{commentId}` | Delete a comment |

Example: write a comment. The `body` is a rich text document sent as a string.

```http
POST /api/v1/projects/12/tasks/340/comments
Content-Type: application/json

{
  "body": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"The login page is ready for review.\"}]}]}"
}
```

All comment endpoints and fields are in the [comments reference](reference/api/comments.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | The body is missing |
| 400 | `INVALID_RICH_TEXT` | The text is empty, too long or not a valid document |
| 400 | `INVALID_MENTION` | Someone mentioned is not a member of the project |
| 403 | `ACCESS_DENIED` | You may not write, edit or delete this comment |
| 404 | `RESOURCE_NOT_FOUND` | The project, task or comment does not exist, or you cannot see it |
| 409 | `CONFLICT` | The project is completed or archived |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived |

## For developers

- **Where the rules are:** [CommentService](../src/main/java/team/sprintory_backend/comment/services/CommentService.java) for permissions, editing and deleting; [RichTextParser](../src/main/java/team/sprintory_backend/common/richtext/RichTextParser.java) for the text; [MentionService](../src/main/java/team/sprintory_backend/mention/services/MentionService.java) for mentions.
- **Deleted comments** are not filtered out automatically, because the list shows them as placeholders. Code that reads a `TaskComment` must check `isDeleted()` and must never return the text of a deleted one.
- **Order of work:** mentions are checked before anything is saved, so a comment with a wrong mention changes nothing.
- **Notifications** are not sent by this service. It publishes an event, and the notification module decides who is told.
- **Fields:** see the [comment DTOs](reference/dto/comment.md).

**Related guides:** [Rich text and mentions](mentions-docs.md) · [Notifications](notifications-docs.md) · [Task history](task-history-docs.md) · [Tasks](tasks-docs.md)
