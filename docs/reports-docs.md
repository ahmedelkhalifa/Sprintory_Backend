# Progress, sprint and workload reports

Reports are computed on demand in consistent read-only transactions; no report rows need periodic regeneration. Actual project membership and VIEW_WORK are required for progress/sprint; workload history uses WorkloadService.scope and distinguishes ALL/OWN. A workspace admin who is not a project member cannot export its work.

- **Progress:** live top-level tasks, DONE category, percent by points when estimated points exist, otherwise by task count. Unestimated = zero points; completion-day trend uses the last matching history status or creation fallback. Milestones and schedule conflicts use the same domain calculators, respecting filters.
- **Sprint:** for ended sprints, frozen commitments/outcomes prevail over today's edits. Scope changes distinguish added/removed/carried-over; cancelled and imported missing-snapshot values are not manufactured as zero. A live sprint uses current data. Historical report rows may include deleted task snapshots.
- **Workload history:** includes relevant historic allocation spans and former members, not just current capacity; a closed project contributes before closed_at, not after. AllocationLoad is the shared sweep-line calculator.
- **Time:** see [time report](time-reporting-docs.md). Use the same filter data for exports and assistant summaries.

Report DTOs are separated from the calculations and pure calculators are tested independently; alter these instead of adding independent formulas in charts, health or AI. Exports authorize the same scope before generating bytes.

## Implementation reference

- REST: [Reports](reference/api/reports.md).
- [report DTOs and enums](reference/dto/report.md).
- [ProgressReportService](../src/main/java/team/sprintory_backend/report/services/ProgressReportService.java).
- [ProgressReportCalculator](../src/main/java/team/sprintory_backend/report/services/ProgressReportCalculator.java).
- [SprintReportService](../src/main/java/team/sprintory_backend/report/services/SprintReportService.java).
- [SprintReportCalculator](../src/main/java/team/sprintory_backend/report/services/SprintReportCalculator.java).
- [WorkloadHistoryService](../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryService.java).
- [WorkloadHistoryCalculator](../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryCalculator.java).
- Related: [report-exports-docs](report-exports-docs.md), [project-health-docs](project-health-docs.md), [burndown-docs](burndown-docs.md), [time-reporting-docs](time-reporting-docs.md), [workload-docs](workload-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
