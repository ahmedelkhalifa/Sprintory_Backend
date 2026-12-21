# Scrum sprint planning and lifecycle

## State transitions
Sprint planning is Scrum-only. MANAGE_SPRINTS (Scrum Master) controls planning, editing, starting, moving work and completion; CANCEL_SPRINTS (Product Owner and PM) controls cancellation. VIEW_WORK permits reads. A sprint moves PLANNED → ACTIVE → COMPLETED or CANCELLED. One active sprint per project is enforced in SQL. Ended sprints are immutable. Dates are checked for overlapping occupied periods; an ended sprint releases the day it ended. Starting requires the normal goal/date validation.

The active sprint has commitments, scope changes, availability/capacity and task counts. Top-level tasks hold sprint membership; subtasks inherit. Use the move endpoint to move tasks into a sprint or backlog; after start the scope history tracks changes. The history endpoint is paginated, with ended sprints newest first.

## Closing and cancelling
Read close-preview before deciding the goal result and the destination for unfinished tasks. Completion before endDate requires confirmEarlyClose. Cancel requires a reason. Closing/cancelling freezes points and outcomes; unfinished parents carry over to the backlog or an eligible planned sprint, are ranked before existing destination work, and increment carryOverCount. Snapshot the closing state before carry-over changes the memberships. Audit and notification events are emitted with the committed transition. Never write status directly or recreate a sprint to emulate completion.

Capacity suggestions use working days, availability and recent completed sprint data. Velocity excludes cancelled sprints and those without recorded points. Burndown and velocity share the same service/calculator as reports.

## Implementation reference

- REST: [Sprints](reference/api/sprints.md).
- [sprint DTOs and enums](reference/dto/sprint.md).
- [SprintService](../src/main/java/team/sprintory_backend/sprint/services/SprintService.java).
- [SprintStatus](../src/main/java/team/sprintory_backend/sprint/models/SprintStatus.java).
- [SprintScopeHistoryWriter](../src/main/java/team/sprintory_backend/sprint/services/SprintScopeHistoryWriter.java).
- [SprintCapacityCalculator](../src/main/java/team/sprintory_backend/sprint/services/SprintCapacityCalculator.java).
- [SprintSnapshotWriter](../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotWriter.java).
- Related: [burndown-docs](burndown-docs.md), [retrospectives-docs](retrospectives-docs.md), [tasks-docs](tasks-docs.md), [report-exports-docs](report-exports-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
