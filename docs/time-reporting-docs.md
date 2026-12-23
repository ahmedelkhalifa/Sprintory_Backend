# Time reporting and scopes

The original task time entries endpoint with omitted scope, mine=true or scope=mine returns personal entries; explicit scope=all selects the paged report handler. TIME_VIEW_ALL (PM, PO, SM) is needed to read another member's entries; workspace admin status alone is not sufficient. Aggregate endpoints respect the effective caller/filter scope.

The query uses one project-bound predicate for page and aggregates in a repeatable-read transaction. Exclude deleted tasks and deleted entries; apply date range, person, sprint, milestone and task filters consistently. Subtask sprint/milestone derives from the current parent association; these are not historical assignment snapshots. Former authors remain identifiable by current name where available, with safe fallback.

Exports reuse the same report service/repository with bounded unpaged export handling; never total just a visible page or expose another user's notes via assistant tools.

## Implementation reference

- REST: [Time logging](reference/api/time-logging.md), [Reports](reference/api/reports.md).
- [timelog DTOs and enums](reference/dto/timelog.md).
- [report DTOs and enums](reference/dto/report.md).
- [TimeReportService](../src/main/java/team/sprintory_backend/timelog/services/TimeReportService.java).
- [TimeReportRepository](../src/main/java/team/sprintory_backend/timelog/repositories/TimeReportRepository.java).
- Related: [time-logging-docs](time-logging-docs.md), [reports-docs](reports-docs.md), [report-exports-docs](report-exports-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
