# Privileged Jira import

This is a one-time, project-scoped migration utility, not an always-on integration. Disabled by default through SPRINTORY_JIRA_IMPORT_ENABLED. Enable only in an explicitly authorized migration window. The preview and execute routes accept the multipart inputs in the controller reference; preview analyzes data before any write. Read the actual import service and report before executing; do not assume every Jira field/feature maps into Sprintory. Imported objects are scoped to the destination project, and provenance (V17) supports matching/repeated import handling.

Preserve task keys/provenance, descriptions through the existing rich-text conversion, and historical sprint semantics. Jira-imported sprints without recorded commitments/outcomes must not manufacture velocity. Back up the destination database and attachments, verify counts/duplicates and permissions in preview, and review results after execute. Disable the flag immediately after cutover. Do not use a production import as a test environment.

The legacy text repair is a separate, separately gated operation; see its guide. Neither feature is an OAuth synchronization service.

## Implementation reference

- REST: [Jira import](reference/api/jira-import.md).
- [jiraimport DTOs and enums](reference/dto/jiraimport.md).
- [JiraImportService](../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java).
- [JiraImportController](../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraImportController.java).
- Related: [jira-format-repair-docs](jira-format-repair-docs.md), [tasks-docs](tasks-docs.md), [sprints-docs](sprints-docs.md), [deployment](deployment.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
