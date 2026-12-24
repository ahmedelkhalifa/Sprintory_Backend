# Time logging

## Overview

People can log how much time they worked on a task or subtask, for example "1 hour 30 minutes on Monday". The task then shows how much time has been spent on it in total.

Each entry belongs to the person who wrote it, and only that person can change it. Overviews for managers are described in [Time reports](time-reporting-docs.md).

## Who can do what

| Action | Who |
| --- | --- |
| See the total time of a task | Every project member |
| Log time | Every project member except Viewers |
| See one's own entries | Every project member |
| Edit and delete one's own entries | Every project member except Viewers |
| Change someone else's entries | Nobody |
| See everyone's entries | Project Manager, Product Owner or Scrum Master |

A workspace admin who is not a member of the project has no access to its times.

## How it works

### Logging time

An entry has a date, a duration in minutes and an optional note. Time can be logged on any task or subtask of an active project, also when the task is finished or its sprint has ended.

### Totals

A task's total has two parts: time logged on the task itself and time logged on its subtasks. Times of people who have left the project still count.

### Privacy

The [task history](task-history-docs.md) shows that time was logged, by whom, how much and for which day. It never shows the note.

## Rules and limits

- An entry has from 1 to 1,440 minutes (24 hours).
- One person can log at most 24 hours per day in a workspace, counted over all its projects.
- The date can be in the past or today. One day in the future is accepted because of different time zones.
- The note is plain text of up to 500 characters.
- A deleted entry can't be restored.
- Entries of a deleted task still count towards the 24 hours, but not in totals.
- In a completed or archived project, or an archived workspace, times can only be read.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/tasks/{taskId}/time-entries` | Log time on a task or subtask |
| `GET /api/v1/tasks/{taskId}/time-entries` | List one's own entries on a task |
| `GET /api/v1/tasks/{taskId}/time-summary` | Read the totals of a task |
| `PUT /api/v1/time-entries/{entryId}` | Edit an entry |
| `DELETE /api/v1/time-entries/{entryId}` | Delete an entry |

Example: log 90 minutes.

```http
POST /api/v1/tasks/42/time-entries
Content-Type: application/json

{
  "workDate": "2027-03-08",
  "minutes": 90,
  "note": "Wrote the validation"
}
```

The API accepts whole minutes only. Input such as "1h 30m" must be converted before sending. An edit replaces all three fields, so leaving out the note removes it.

All time endpoints and fields are in the [time logging reference](reference/api/time-logging.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_TIME_ENTRY` | The duration, date or note breaks a rule. The message says which one. |
| 400 | `BAD_REQUEST` | The request can't be read, for example because the minutes are not a whole number. |
| 403 | `ACCESS_DENIED` | The person is a Viewer, or the entry belongs to someone else. |
| 404 | `RESOURCE_NOT_FOUND` | The task or entry does not exist, or the person is not in the project. |
| 409 | `TIME_DAILY_LIMIT_EXCEEDED` | The day would have more than 24 hours. |
| 409 | `CONFLICT` | The project is completed or archived. |
| 409 | `WORKSPACE_ARCHIVED` | The workspace is archived. |

## For developers

- **Where the rules are:** [TimeEntryRules](../src/main/java/team/sprintory_backend/timelog/services/TimeEntryRules.java) checks the values, and [TimeEntryService](../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java) does the rest.
- **Locking:** each change first locks the project row and then takes a PostgreSQL advisory lock for this person and workspace. The second lock is needed because the 24-hour limit covers several projects.
- **New ways to write entries**, such as an import, must take the same locks and check the limit. Writing directly with SQL would skip it.
- **Totals** are calculated on every read and never stored.
- **Author:** the author's ID has no foreign key, so entries remain when an account is deleted.
- **Fields:** see the [time DTOs](reference/dto/timelog.md).

**Related guides:** [Time reports](time-reporting-docs.md) · [Tasks](tasks-docs.md) · [Task history](task-history-docs.md)
