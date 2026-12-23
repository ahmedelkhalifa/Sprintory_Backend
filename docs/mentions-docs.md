# Rich text and mentions

RichTextParser is the central boundary for TipTap JSON in comments, chat, task descriptions and retrospective cards. The allowed nodes/marks and attributes are defined in the parser; unknown nodes, malformed JSON, unsafe link schemes and unsupported attributes are rejected or normalized according to that implementation. The store is normalized JSON, not HTML. Links are limited to http, https and mailto. Older task description rows can contain plain text; do not assume every stored string parses.

Mention nodes carry attrs kind, id and label (kind user or team); labels are display snapshots, not identity. The mentionables endpoint returns only users/teams allowed in this project. MentionService.newlyMentionedUserIds compares the old and new document and validates new targets against membership; a team expands only to its members in the project. Removed references in a historical document do not grant access. Response mention-name projections may update display names without rewriting history.

Producers publish IDs after validating; notification listeners resolve current recipients, remove the actor and recheck visibility. Do not send mentions from the frontend separately or emit notifications before validation/commit. Render links and text safely in the client. The parser is the authoritative node/mark allowlist.

## Implementation reference

- REST: [Mentions](reference/api/mentions.md).
- [mention DTOs and enums](reference/dto/mention.md).
- [comment DTOs and enums](reference/dto/comment.md).
- [RichTextParser](../src/main/java/team/sprintory_backend/common/richtext/RichTextParser.java).
- [RichTextDocument](../src/main/java/team/sprintory_backend/common/richtext/RichTextDocument.java).
- [MentionService](../src/main/java/team/sprintory_backend/mention/services/MentionService.java).
- Related: [comments-docs](comments-docs.md), [project-chat-docs](project-chat-docs.md), [notifications-docs](notifications-docs.md), [retrospectives-docs](retrospectives-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
