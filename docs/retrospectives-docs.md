# Retrospectives

## Overview

A retrospective is a short team review after a sprint. The team writes down what went well, what should improve and which ideas it has, votes on what matters most, and turns the best points into tasks.

Each sprint can have one retrospective, after it has been completed or cancelled. Retrospectives exist only in Scrum projects.

## Who can do what

| Action | Who |
| --- | --- |
| Read a retrospective | Every project member |
| Add cards, edit and delete one's own cards, vote | Every project member except Viewers |
| Open and close a retrospective | Scrum Master, Product Owner or Project Manager |
| Create action items | Scrum Master, Product Owner or Project Manager |
| Delete someone else's card | Scrum Master, Product Owner or Project Manager |

Nobody can edit another person's card.

## How it works

```mermaid
stateDiagram-v2
  [*] --> Open: open for an ended sprint
  Open --> Closed: close
  Closed --> [*]
```

### 1. Open

When a sprint ends, the people who can manage retrospectives get a reminder. One of them opens the retrospective, and the other project members are notified. If two people open it at the same moment, both get the same one.

### 2. Collect cards

Everyone adds cards to three columns:

| Column | For |
| --- | --- |
| `WENT_WELL` | What went well |
| `TO_IMPROVE` | What should improve |
| `IDEAS` | Ideas to try |

Cards show who wrote them and can [mention](mentions-docs.md) people and teams.

### 3. Vote

Each person has 3 votes per retrospective and can give a card at most one. A vote can be taken back while the retrospective is open. If a card is deleted, everyone who voted for it gets that vote back.

### 4. Create action items

An action item becomes a normal task with an owner and the label `retro-action`. It goes to the backlog or to a planned sprint. The retrospective always shows the current state of the task.

A new retrospective also lists the unfinished action items of the previous one, so that they are not forgotten.

### 5. Close

After closing, cards, votes and the list of action items can't change any more, and the retrospective can't be opened again. The tasks created from it continue as normal.

## Rules and limits

- The sprint must be completed or cancelled. There is no deadline after that.
- A card has up to 1,000 characters. Its column can't be changed; delete the card and add it again.
- The owner of an action item must be a project member.
- Changes by other people appear after a refresh.
- In a completed or archived project, or an archived workspace, retrospectives can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/sprints/{sprintId}/retro` | Open the retrospective, or return the existing one |
| `GET /api/v1/retros/{retroId}` | Read the whole retrospective |
| `POST /api/v1/retros/{retroId}/items` | Add a card |
| `PATCH /api/v1/retro-items/{itemId}` | Edit one's own card |
| `DELETE /api/v1/retro-items/{itemId}` | Delete a card |
| `POST /api/v1/retro-items/{itemId}/votes` | Vote for a card |
| `DELETE /api/v1/retro-items/{itemId}/votes` | Take a vote back |
| `POST /api/v1/retros/{retroId}/actions` | Create an action item |
| `POST /api/v1/retros/{retroId}/close` | Close the retrospective |

Example: turn a card into a task in a planned sprint.

```http
POST /api/v1/retros/5/actions
Content-Type: application/json

{
  "title": "Automate the release notes",
  "ownerId": 7,
  "itemId": 31,
  "sprintId": 43
}
```

`itemId` and `sprintId` are optional. Without a sprint, the task goes to the end of the backlog.

All retrospective endpoints and fields are in the [retrospectives reference](reference/api/retrospectives.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A required field is missing or too long. |
| 400 | `BAD_REQUEST` | The owner is not a project member, or the chosen sprint is not a planned one. |
| 400 | `INVALID_RICH_TEXT` | The card is empty, too long or not in the expected format. |
| 400 | `INVALID_MENTION` | The card mentions someone who is not in the project. |
| 403 | `ACCESS_DENIED` | The person's role does not allow this action, or the card belongs to someone else. |
| 404 | `RESOURCE_NOT_FOUND` | The sprint, retrospective or card does not exist, or the person can't see it. |
| 409 | `RETRO_SPRINT_NOT_ENDED` | The sprint is still planned or active. |
| 409 | `RETRO_CLOSED` | The retrospective is closed. |
| 409 | `ALREADY_VOTED` | The person has already voted for this card. |
| 409 | `NO_VOTES_LEFT` | The person has used all 3 votes. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [RetroService](../src/main/java/team/sprintory_backend/retro/services/RetroService.java) contains all of them.
- **Locking:** every change inside a retrospective locks the project row first and the retrospective row second. Always keep this order, because the opposite order can make two requests wait for each other forever. A card is loaded only after both locks.
- **Votes** are counted under the same lock, so two quick clicks can't spend a fourth vote.
- **Action items** are created through `TaskApiService`, like any other task. The retrospective stores the task's ID and key, so a deleted task can still be shown by its key.
- **Fields:** see the [retrospective DTOs](reference/dto/retro.md).

**Related guides:** [Sprints](sprints-docs.md) · [Tasks](tasks-docs.md) · [Mentions](mentions-docs.md) · [Notifications](notifications-docs.md)
