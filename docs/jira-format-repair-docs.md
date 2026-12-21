# Legacy Jira rich-text repair

The one-off format repair handles previously imported Jira text using existing provenance and rich-text parsing. It is independently disabled by default (SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED=false). Use the authorized project-scoped preview and inspect its output and affected IDs before execution. The repair is not a new import and must not overwrite arbitrary non-imported user text. The service and DTO define the exact matching/repair results; verify them against a copy of the real dataset.

Back up before executing. Run only during an approved window with the proper permission, verify affected text and counts, then disable again. Never leave the feature enabled for normal production startup. Test malformed legacy inputs and cross-project provenance rather than running blind updates.

## Implementation reference

- REST: [Jira import](reference/api/jira-import.md).
- [jiraimport DTOs and enums](reference/dto/jiraimport.md).
- [JiraFormatRepairService](../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java).
- [JiraFormatRepairController](../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraFormatRepairController.java).
- Related: [jira-import-docs](jira-import-docs.md), [mentions-docs](mentions-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
