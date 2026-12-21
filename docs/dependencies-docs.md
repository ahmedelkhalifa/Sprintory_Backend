# Task dependency graph

A dependency is a directed blocks link between tasks of the same visible project. Read needs VIEW_WORK; add/remove need DEPENDENCY_MANAGE and writable work. Self-links, duplicates and cycles are refused. DependencyGraph performs cycle checks; a cycle error provides cyclePath for the client. Never create an inverse link separately for blocked-by: it is the view of the same edge.

An open blocker is a live task not in a DONE category. BlockedStateService computes the blocked state consumed by the board, movement rules and schedule. Finish/remove a blocker to update dependent work. A user-confirmed move can override the normal blocked warning where the task service supports it; integrations without a human confirmation skip unsafe auto-moves. All modifications go through the service, preserve existing task history/events, and use project-scoped IDs. Bulk risk/priority calculations use loaded graph facts instead of one query per task.

## Implementation reference

- REST: [Dependencies](reference/api/dependencies.md).
- [dependency DTOs and enums](reference/dto/dependency.md).
- [DependencyService](../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java).
- [DependencyGraph](../src/main/java/team/sprintory_backend/dependency/services/DependencyGraph.java).
- [BlockedStateService](../src/main/java/team/sprintory_backend/dependency/services/BlockedStateService.java).
- Related: [tasks-docs](tasks-docs.md), [schedule-docs](schedule-docs.md), [ai-docs](ai-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
