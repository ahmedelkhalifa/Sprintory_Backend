# Burndown, velocity and capacity

Scrum burndown is read-only and available to callers with VIEW_WORK. SprintSnapshotWriter records daily scope and done points, keyed by sprint and UTC day. Start, close/cancel and the nightly 23:55 UTC snapshot job persist snapshots; active today's values are live. Ended sprint snapshots are frozen; the final snapshot runs before unfinished work leaves the sprint.

BurndownCalculator receives data and today, builds ideal/actual values, repeats missing-day values and uses a 10% status threshold. Working-day handling and missed working days are part of the pure calculator; do not substitute a simple calendar-day line in the frontend or AI engine. Done = DONE column, live top-level points only, unestimated tasks tracked separately.

Velocity and capacity use the last three completed sprints with recorded points (not canceled and not unavailable imported values). If no recorded samples exist, do not manufacture a zero baseline. Use the existing calculator for the shared average; changes to that rule require matching regression tests for capacity, reports and risks.

## Implementation reference

- REST: [Sprints](reference/api/sprints.md).
- [sprint DTOs and enums](reference/dto/sprint.md).
- [BurndownCalculator](../src/main/java/team/sprintory_backend/sprint/services/BurndownCalculator.java).
- [SprintSnapshotWriter](../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotWriter.java).
- [SprintSnapshotJob](../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotJob.java).
- [SprintCapacityCalculator](../src/main/java/team/sprintory_backend/sprint/services/SprintCapacityCalculator.java).
- [SprintService](../src/main/java/team/sprintory_backend/sprint/services/SprintService.java).
- Related: [sprints-docs](sprints-docs.md), [reports-docs](reports-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
