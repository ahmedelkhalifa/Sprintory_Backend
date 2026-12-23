# Boards, columns and WIP limits

## Board structure
Each project has its own columns, initialized by the Scrum or Kanban template strategy. Names may change; column IDs remain stable. Category is TODO, IN_PROGRESS or DONE; do not infer completion from a label or column position. Keep at least one TODO and DONE and 2–10 live columns. Kanban Backlog is fixed at position zero and TODO.

CONFIGURE_BOARD permits column management, including create/rename/reorder/category updates and delete. The project must be writable. Column deletion is soft; if there are tasks in it, provide a valid destination. Moving tasks to DONE observes blocker/open-subtask confirmation rules and records history. Unique live column names and positions use database constraints. In Scrum the board returns active sprint counts distinct from project-wide counts; scope the board view to active work rather than treating those fields as interchangeable.

## Moving work and soft WIP
Task position is sparse; a move specifies destination and neighboring task through the task API (null afterTaskId means first). TaskRanks computes positions and rebalances only when a gap is exhausted. Changes serialize with the project lock. Scrum backlog uses backlog rank; Kanban backlog is a board column. Only Kanban supports WIP limits and not Backlog or DONE. The check counts top-level tasks; exceeding a limit warns, not rejects. Subtasks are not independent WIP cards. Subscribe to the project work stream and refetch after invalidation; do not rely on the event as a durable change log.

## Implementation reference

- REST: [Board columns](reference/api/board-columns.md), [Projects](reference/api/projects.md).
- [project DTOs and enums](reference/dto/project.md).
- [task DTOs and enums](reference/dto/task.md).
- [ProjectBoardService](../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java).
- [ProjectBoardStrategies](../src/main/java/team/sprintory_backend/project/strategy/ProjectBoardStrategies.java).
- [TaskApiService](../src/main/java/team/sprintory_backend/task/services/TaskApiService.java).
- [TaskRanks](../src/main/java/team/sprintory_backend/task/services/TaskRanks.java).
- Related: [tasks-docs](tasks-docs.md), [sprints-docs](sprints-docs.md), [realtime-work-docs](realtime-work-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
