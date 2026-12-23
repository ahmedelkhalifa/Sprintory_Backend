# Time reports

## Overview

A time report shows the [time people have logged](time-logging-docs.md) in a project. It lists the single entries and adds them up by person, by task and by day.

Managers can see the times of the whole team. Everyone else sees only their own.

## Who can do what

| Action | Who |
| --- | --- |
| See the times of everyone in the project | Project Manager, Product Owner or Scrum Master |
| See one's own times | Every project member |

A workspace admin who is not a member of the project has no access. A report never allows changing someone else's entries.

## How it works

### Project report

Without filters, the report covers the last 14 days including today. It can be filtered by:

- person
- task or subtask
- text in the task's key or title
- sprint (Scrum only) or milestone
- period

All filters are combined. If a member who is not a manager leaves out the person, they get their own times.

### Task report

Managers can also see all entries of one task, including its subtasks, without a limit on the period.

### Totals

Entries come in pages, but the totals always cover **all** matching entries, not only the page on screen.

## Rules and limits

- The dates are the days on which people worked, not the days on which they entered it.
- The sprint and milestone filters use the task's current sprint and milestone. If a task moves to another sprint, its times move with it in the report.
- Subtasks use the sprint and milestone of their parent.
- Deleted entries and entries of deleted tasks are left out.
- People who have left the project still appear. If the account no longer exists, the name is "Deleted user".
- A page has up to 50 entries.
- Reports also work in completed and archived projects.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/time-entries` | Read the time report of a project |
| `GET /api/v1/tasks/{taskId}/time-entries?scope=all` | Read all entries of a task (managers only) |

Example: the times of one person in two weeks.

```http
GET /api/v1/projects/12/time-entries?userId=8&from=2027-03-01&to=2027-03-14
```

The response contains the entries, `totalMinutes`, and the totals `byUser`, `byTask` and `byDay`.

All filters and fields are in the [time logging reference](reference/api/time-logging.md). Reports can also be downloaded as files, see [Report exports](report-exports-docs.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | A filter, date or page is not valid, or the sprint filter was used in a Kanban project. |
| 403 | `ACCESS_DENIED` | The person asked for someone else's times without being allowed to. |
| 404 | `RESOURCE_NOT_FOUND` | The project or task does not exist, or the person is not in the project. |

## For developers

- **Where the rules are:** [TimeReportService](../src/main/java/team/sprintory_backend/timelog/services/TimeReportService.java) checks access and decides whose times are shown before anything is read. [TimeReportRepository](../src/main/java/team/sprintory_backend/timelog/repositories/TimeReportRepository.java) contains the queries.
- **One set of conditions:** the page, the count and all totals use the same filter in SQL. A new filter must be added there, so that the numbers always match.
- **Consistent numbers:** the whole report is read in one transaction that sees a single state of the data.
- **Two response shapes:** the task endpoint returns a plain list of one's own entries by default, and the paged report only with `scope=all`.
- **Fields:** see the [time DTOs](reference/dto/timelog.md).

**Related guides:** [Time logging](time-logging-docs.md) · [Reports](reports-docs.md) · [Report exports](report-exports-docs.md)
