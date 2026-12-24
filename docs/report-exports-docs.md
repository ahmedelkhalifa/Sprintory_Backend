# Report exports

## Overview

Every report can be downloaded as a file, to share it with people who don't use Sprintory or to continue working with the numbers. PDF is meant for reading and printing. CSV is meant for spreadsheets and other tools.

An export contains the same numbers as the report on the screen, with the same filters. It is created on request and sent directly; no copy is kept on the server.

## Who can do what

| Action | Who |
| --- | --- |
| Export progress, sprint, burndown and velocity | Every project member |
| Export the time report of everyone | Project Manager, Product Owner, Scrum Master |
| Export the time report of yourself | Every other project member |
| Export the workload history | The people who can open it: everyone's data for Project Manager, Product Owner and Scrum Master; your own for other members; not for Viewers |

If a member without access to everyone's time asks for another person's entries, the file contains their own entries instead.

## How it works

1. The client requests a report with `format=pdf` or `format=csv` and the same filters as on the screen.
2. The server checks access, reads the data and creates the file.
3. The download is written to the [audit log](audit-log-docs.md): who exported which report, in which format and with which filters.
4. The complete file is sent. If something fails, the answer is a normal JSON error, never half a file.

### PDF

The PDF contains the project, the filters, who created it and when, charts and the tables behind them. The time report lists at most 1,000 entries in a PDF and says so when there are more. Its totals always include everything.

### CSV

Velocity is a single CSV file. The other reports consist of several tables, so they are sent as a ZIP with one CSV file for each table and an `info.csv` that describes the export.

Text that a spreadsheet could run as a formula is made harmless with a leading `'`.

## Rules and limits

| Rule | Value |
| --- | --- |
| Exports for one person | 10 per minute |
| Size of a file | 20 MB |
| Time to create a file | 15 seconds |
| Exports created at the same time | 2 |

- If a limit is reached, the export is refused. The content is never shortened silently.
- Completed and archived projects can still be exported.
- An unknown filter is refused, so a typing mistake cannot produce the wrong report.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `GET /api/v1/projects/{projectId}/reports/{report}/export` | Export a project report |
| `GET /api/v1/sprints/{sprintId}/report/export` | Export a sprint report |

`{report}` is one of the following:

| Report | Filters |
| --- | --- |
| `progress` | `from`, `to`, `sprintId`, `milestoneId` |
| `burndown` | `sprintId` (required), `unit`, `days` |
| `velocity` | `limit` (1 to 20, normally 6) |
| `time` | `from`, `to`, `q`, `userId`, `taskId`, `sprintId`, `milestoneId`, `groupBy` |
| `workload-history` | `from`, `to` |

Example: download the time report for January as PDF.

```http
GET /api/v1/projects/12/reports/time/export?format=pdf&from=2027-01-01&to=2027-01-31
```

The name of the file is in the `Content-Disposition` header. The endpoints are in the [reports reference](reference/api/reports.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The format, report or a filter is unknown or invalid |
| 403 | `ACCESS_DENIED` | You may not see this report |
| 404 | `RESOURCE_NOT_FOUND` | The project or sprint does not exist, or you cannot see it |
| 409 | `CONFLICT` | The sprint has not started yet |
| 413 | `EXPORT_TOO_LARGE` | The file would be too large. Choose a shorter period or more filters |
| 429 | `EXPORT_RATE_LIMIT` | Too many exports. Try again in a minute |
| 503 | `SERVICE_UNAVAILABLE` | The export took too long, or the server is busy with other exports |

## For developers

- **The path of an export:** [ReportExportService](../src/main/java/team/sprintory_backend/report/export/ReportExportService.java) controls limits and time. [ReportExportData](../src/main/java/team/sprintory_backend/report/export/ReportExportData.java) reads the report through the normal report services, [ReportTables](../src/main/java/team/sprintory_backend/report/export/ReportTables.java) turns it into tables, and an exporter writes [PDF](../src/main/java/team/sprintory_backend/report/export/PdfReportExporter.java) or [CSV](../src/main/java/team/sprintory_backend/report/export/CsvReportExporter.java).
- **Never read report data directly from the tables.** The report services contain the permissions and the calculations.
- **Transactions:** the file is created after the reading transaction has ended. The audit entry is saved before the file is sent.
- **Limits are kept in memory,** so they apply to one backend instance.
- **Font:** PDFs use an included font. `REPORT_EXPORT_FONT` can point to another TrueType file.
- **Not the same as a handover package,** which is created in the background when a project is closed; see [project lifecycle](project-lifecycle-docs.md).

**Related guides:** [Reports](reports-docs.md) · [Time reports](time-reporting-docs.md) · [Burndown and velocity](burndown-docs.md) · [Audit log](audit-log-docs.md)
