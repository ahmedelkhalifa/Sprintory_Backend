# Reports

## Overview

Reports show how a project is doing, so that a team can inform others and make decisions. This guide describes three of them:

- **Progress:** how much of the project is done, what is at risk, and how the work developed over time.
- **Sprint:** what a team planned for one sprint and what it finished.
- **Workload history:** who had too much work in past weeks.

The other reports have their own guides: [burndown and velocity](burndown-docs.md) and [time](time-reporting-docs.md). Every report can also be [downloaded as PDF or CSV](report-exports-docs.md).

A report is calculated when it is opened and is never stored. It only reads data, so opening it changes nothing.

## Who can do what

| Action | Who |
| --- | --- |
| Open the progress and sprint reports | Every project member |
| See everyone in the workload history | Project Manager, Product Owner, Scrum Master |
| See only your own workload history | Members without one of those roles, but not Viewers |

A workspace admin who is not in the project cannot open its reports.

## How it works

### How work is counted

These rules apply to the progress and sprint reports:

- A task is **done** when it is in a column of the category Done. The name of the column does not matter.
- Only top-level tasks count. Subtasks belong to their parent and are not counted separately.
- A percentage uses story points if any counted task has some. Otherwise it uses the number of tasks.
- A task without an estimate counts as 0 points. The report says how many there are.
- Percentages are rounded to whole numbers: 20 of 26 points is 77 %.

### Progress report

The progress report can cover the whole project, one sprint, one milestone or a combination of a sprint and a milestone. It contains:

- **Summary:** tasks and points that are done, in progress and to do, and the percentage completed.
- **Breakdowns** by type, priority and assignee.
- **Milestones** with their progress and status, as on the [milestones](milestones-docs.md) page.
- **Risks:** overdue tasks, blocked tasks and [schedule conflicts](schedule-docs.md).
- **Trend:** tasks created and completed in each week.

The dates `from` and `to` affect only the trend. Without them, it covers the last 30 days. In the trend, a task that was finished, reopened and finished again counts once, in the week it was last finished.

The sprint and milestone filters look at where a task is now. A task that was carried over from a sprint no longer belongs to it here. The sprint report shows what a sprint contained at the time.

### Sprint report

The sprint report works for active, completed and cancelled sprints.

| Number | Meaning |
| --- | --- |
| Committed | Tasks in the sprint when it started |
| Added | Tasks added after the start |
| Removed | Tasks taken out after the start and not put back |
| Completed | Tasks that were done when the sprint ended, or are done now in an active sprint |
| Carried over | Unfinished tasks that moved on when the sprint ended |
| Not done | Unfinished tasks of an active sprint |

The report of an ended sprint is frozen: it uses the estimates saved when the sprint started and ended, so later edits to a task don't change it. The report of an active sprint is live.

The completion percentage compares completed with committed work. It can be more than 100 % when added work was finished too. Sprints imported from Jira have no saved start and end data. Their numbers are `null`, which means "unknown", not zero.

### Workload history

This report shows each person's workload for past weeks, from Monday to Sunday. For each week it uses the busiest day, not an average. The levels are the same as on the [workload](workload-docs.md) page:

| Level | Allocation |
| --- | --- |
| `NOT_ALLOCATED` | 0 % |
| `NORMAL` | 1 to 80 % |
| `NEAR_FULL` | 81 to 100 % |
| `OVERALLOCATED` | More than 100 % |

People who have left the project still appear for the time they were members. Work in other projects is included in the total, but those projects are not named. A completed or archived project counts only for the days before it was closed.

Allocations are not versioned. If someone edits a past allocation, the report shows the new value.

## Rules and limits

- The trend of the progress report covers at most 366 days.
- The workload history covers at most 26 weeks and no future weeks. Without dates it shows the last 8 complete weeks.
- `from` and `to` must be sent together or not at all.
- Sprint filters and sprint reports exist only in Scrum projects.
- Reports stay available for completed and archived projects.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/reports/progress` | Progress report; filter with `sprintId`, `milestoneId`, `from` and `to` |
| `GET /api/v1/sprints/{sprintId}/report` | Report of one sprint |
| `GET /api/v1/projects/{projectId}/reports/workload-history` | Workload history; choose the weeks with `from` and `to` |

Example: progress of one milestone, with the trend for January.

```http
GET /api/v1/projects/12/reports/progress?milestoneId=5&from=2027-01-01&to=2027-01-31
```

All report endpoints and fields are in the [reports reference](reference/api/reports.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The dates are incomplete, in the wrong order or too far apart |
| 403 | `ACCESS_DENIED` | Viewers cannot open the workload history |
| 404 | `RESOURCE_NOT_FOUND` | The project, sprint or milestone does not exist, or you cannot see it |
| 409 | `CONFLICT` | The sprint has not started yet |

## For developers

- **Where the rules are:** in calculators that don't use the database: [ProgressReportCalculator](../src/main/java/team/sprintory_backend/report/services/ProgressReportCalculator.java), [SprintReportCalculator](../src/main/java/team/sprintory_backend/report/services/SprintReportCalculator.java) and [WorkloadHistoryCalculator](../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryCalculator.java). Test changes to the rules there.
- **Loading data:** [ProgressReportService](../src/main/java/team/sprintory_backend/report/services/ProgressReportService.java), [SprintReportService](../src/main/java/team/sprintory_backend/report/services/SprintReportService.java) and [WorkloadHistoryService](../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryService.java) read everything in one consistent transaction.
- **One source for each number:** milestones, conflicts and workload come from the services of their own pages, so the report always matches those pages. Don't copy their rules.
- **Reused elsewhere:** exports and the assistant's summaries use the same services.
- **Fields:** see the [report DTOs](reference/dto/report.md).

**Related guides:** [Report exports](report-exports-docs.md) · [Project health](project-health-docs.md) · [Burndown and velocity](burndown-docs.md) · [Time reports](time-reporting-docs.md) · [Workload](workload-docs.md)
