# Milestones and deliverables

Milestones have a named target date. VIEW_WORK reads; MILESTONE_MANAGE (PM/PO) creates, edits, deletes/restores; MILESTONE_LINK binds or unbinds tasks. An administrator outside the project does not inherit these permissions. Service writes lock the project, enforce unique live name/limit (50), and validate all task IDs.

A live top-level task links to at most one milestone; subtasks inherit from the parent. Delete is soft and unlinks **all** tasks, even deleted tasks; restore does not restore links. Link changes record task history. Progress and status are not stored: count live top-level tasks, DONE means board category DONE, calculate by points where available, otherwise counts. MilestoneProgress and MilestoneStatus are the source used by reports, Gantt, health and assistant scoring. Do not treat an empty milestone as done or invent progress.

## Implementation reference

- REST: [Milestones](reference/api/milestones.md).
- [milestone DTOs and enums](reference/dto/milestone.md).
- [MilestoneService](../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java).
- [MilestoneProgress](../src/main/java/team/sprintory_backend/milestone/dto/MilestoneProgress.java).
- [MilestoneStatus](../src/main/java/team/sprintory_backend/milestone/models/MilestoneStatus.java).
- Related: [schedule-docs](schedule-docs.md), [project-health-docs](project-health-docs.md), [reports-docs](reports-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
