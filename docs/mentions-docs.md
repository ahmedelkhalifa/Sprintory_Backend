# Rich text and mentions

## Overview

Several places in Sprintory accept formatted text: task and subtask descriptions, comments, chat messages and retrospective cards. They all use the same format and the same rules, which are described here.

Inside that text, a person or a team can be mentioned with `@`. A mentioned person gets a notification, so a mention is the way to ask someone to look at something.

## Who can do what

| Action | Who |
| --- | --- |
| Mention someone | Anyone who may write that text |
| Be mentioned | Every project member, including Viewers |
| Be reached by a team mention | Members of that team who are also in the project |

## How it works

### Mentioning someone

1. The user types `@` in the editor. The client asks for suggestions, which are limited to people and teams of this project.
2. The user picks a person or a team, and the editor adds a mention to the text.
3. When the text is saved, the server checks every mention that was not in the previous version.
4. Each newly mentioned person gets one notification. A team mention reaches the team's members who are in the project at that moment.

Mentions that were already in the text are not checked or announced again. A text therefore stays editable after someone mentioned in it has left the project.

Mentioning yourself sends nothing. A mention reaches people even if they stopped watching the task.

### The text format

Texts are TipTap documents: JSON that describes paragraphs, lists and formatting. The document is sent as a string inside the request. The server checks it, keeps only what is allowed and stores the cleaned copy. It never stores HTML.

| Kind | Allowed |
| --- | --- |
| Blocks | Paragraph, headings 1 to 3, bullet list, ordered list, quote, code block, horizontal rule, table |
| Inside a line | Text, line break, mention |
| Formatting | Bold, italic, underline, strikethrough, code, link |

A mention looks like this. The `id` says who is meant; the `label` is only the name at the time of writing.

```json
{ "type": "mention", "attrs": { "kind": "user", "id": 17, "label": "Ada Lovelace" } }
```

`kind` is `user` or `team`.

### Showing names

People and teams can be renamed. Responses therefore contain a `mentions` list with the current names. Show those, and use the label only when a name is missing from the list.

## Rules and limits

- An unknown block or formatting type is refused. An unknown attribute is removed.
- Links may use only `http`, `https` or `mailto`, and may be at most 2,000 characters long.
- Tables cannot have merged cells or contain other tables.
- A document can be nested at most 20 levels deep and can mention at most 50 different people and teams.
- Length limits belong to the feature: for example 10,000 characters for a comment or chat message and 1,000 for a retrospective card.
- There is no mention for "everyone".
- The suggestions contain at most 10 people and 5 teams, and never the person asking. People are found by name or email.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/mentionables?q=` | Suggest people and teams that can be mentioned |

Example: suggestions for "ad".

```http
GET /api/v1/projects/12/mentionables?q=ad
```

The endpoint and its fields are in the [mentions reference](reference/api/mentions.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_RICH_TEXT` | The text is not a valid document, is too long or contains something that is not allowed |
| 400 | `INVALID_MENTION` | A mentioned person is not in the project, or a team has no member in it |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or you cannot see it |

## For developers

- **Where the rules are:** [RichTextParser](../src/main/java/team/sprintory_backend/common/richtext/RichTextParser.java) holds the list of allowed blocks, formatting and attributes. [MentionService](../src/main/java/team/sprintory_backend/mention/services/MentionService.java) compares the old and new text and checks new mentions.
- **Using it in a new feature:** parse the text, ask `newlyMentionedUserIds` before writing anything, save, and then publish the mention event with the returned ids. The notification module removes the author and anyone who is not in the project.
- **Old descriptions** can still be plain text. Code that reads a stored task description must accept that.
- **Displaying text:** clients should build the page from the document's nodes and never insert the text as HTML.
- **Fields:** see the [mention DTOs](reference/dto/mention.md).

**Related guides:** [Comments](comments-docs.md) · [Project chat](project-chat-docs.md) · [Retrospectives](retrospectives-docs.md) · [Notifications](notifications-docs.md)
