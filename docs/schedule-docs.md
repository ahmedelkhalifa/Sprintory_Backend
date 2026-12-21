# Timeline, date pairs and conflicts

The schedule is a read-only project timeline, assembled from live task dates, links, milestones and sprint information with project access. The task API owns date writes: startDate and dueDate must be a valid pair, with explicit clear behavior in the request. The timeline returns unscheduled work separately rather than inventing dates. Use the schedule filter contract and service projections for tasks and dependencies; hidden work never appears in another project.

ScheduleConflicts is the shared conflict calculator. It detects dependency order conflicts (inclusive finish; same-day blocked start conflicts unless blocker is DONE) and open tasks ending after their milestone target date; the task service compares conflicts before and after a proposed date change. If a new conflict is introduced, it returns 409 SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED with conflict details and saves nothing. Retry with confirmScheduleConflict only after a user confirms, preserving other confirmations as needed. Reports and health reuse the same result, not a duplicate implementation.

## Implementation reference

- REST: [Schedule](reference/api/schedule.md).
- [schedule DTOs and enums](reference/dto/schedule.md).
- [ScheduleService](../src/main/java/team/sprintory_backend/schedule/services/ScheduleService.java).
- [ScheduleRepository](../src/main/java/team/sprintory_backend/schedule/repositories/ScheduleRepository.java).
- [ScheduleConflicts](../src/main/java/team/sprintory_backend/schedule/services/ScheduleConflicts.java).
- Related: [tasks-docs](tasks-docs.md), [dependencies-docs](dependencies-docs.md), [reports-docs](reports-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
