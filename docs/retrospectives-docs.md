# Sprint retrospectives

Retrospectives are for ended sprints. Opening is idempotent and uses the project lock plus unique sprint ID. VIEW_WORK reads; RETRO_CONTRIBUTE allows members other than Viewers to add/edit/delete their own cards and vote; RETRO_MANAGE (PM, PO, SM) opens, closes, adds action items and moderates. Work mutations stop when the retro or project is read-only.

Cards are rich text (1,000 characters), with mention validation. A participant has one vote per card and three votes per retro; duplicate votes and exhausted budgets use separate conflict codes. Deleting a card soft-deletes it and removes its votes. Retrospective action items are real tasks created through TaskApiService (retro-action label); optional planned-sprint assignment uses the normal sprint rules. Retain the task key snapshot even if that task is later deleted.

Every write inside a retro takes the retro lock before the project lock. Load mutable cards after locking. Open/close/reminder events and newly mentioned people flow through normal notifications. Close can be performed only through RetroService, not by changing the entity directly.

## Implementation reference

- REST: [Retrospectives](reference/api/retrospectives.md).
- [retro DTOs and enums](reference/dto/retro.md).
- [RetroService](../src/main/java/team/sprintory_backend/retro/services/RetroService.java).
- [RetrospectiveRepository](../src/main/java/team/sprintory_backend/retro/repositories/RetrospectiveRepository.java).
- Related: [sprints-docs](sprints-docs.md), [tasks-docs](tasks-docs.md), [mentions-docs](mentions-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
