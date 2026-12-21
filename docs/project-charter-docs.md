# Project charter

The charter stores the project's goals, scope and stakeholders with project-level access. Actual project membership is required to read (404 for an admin outside the project); EDIT_CHARTER governs modifications. The charter is not a separate project or an alternate membership store. Goals and stakeholders are edited through their scoped endpoints; use their IDs and request DTOs, not an entire replacement of unrelated fields.

Review ProjectCharterService for per-field and lifecycle validation, audit behavior and read-only errors. A project that is completed or archived cannot have its charter rewritten; read the saved charter instead. Keep stakeholder content distinct from project member permissions. Test cross-project goal/stakeholder IDs, stale edits, and read-only lifecycle.

## Implementation reference

- REST: [Project charter](reference/api/project-charter.md).
- [project DTOs and enums](reference/dto/project.md).
- [ProjectCharterService](../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java).
- Related: [projects-docs](projects-docs.md), [roles-docs](roles-docs.md), [project-lifecycle-docs](project-lifecycle-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
