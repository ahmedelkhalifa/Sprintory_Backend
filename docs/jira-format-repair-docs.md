# Jira format repair

## Overview

An early version of the [Jira import](jira-import-docs.md) stored descriptions and comments with Jira's formatting signs, for example `*bold*` or `||table||`, as plain text. The current import converts them correctly. The format repair corrects texts that were imported before.

You need it only for a project that was imported with the early version. It is turned off by default.

## Who can do what

| Action | Who |
| --- | --- |
| Preview and run the repair | Project Manager |

## How it works

1. **Preview:** upload the same CSV file that was used for the import. The answer lists every text and says whether it can be repaired. It also contains a `planToken` that stands for exactly this result. Nothing is changed.
2. **Check** the list.
3. **Repair:** upload the same file again with the `planToken` and the word `REPAIR`. All texts are repaired together, or none if something has changed since the preview.
4. **Check again:** a second preview should find nothing left to repair.

### Which texts are repaired

A text is changed only if it is certain that nobody has edited it since the import:

- The task was created by the import and has not been deleted.
- The description is exactly what the early version stored, and its history shows no edit.
- A comment matches exactly one comment in the file and was not edited or deleted.

In all other cases the text stays as it is, and the preview gives the reason:

| Result | Meaning |
| --- | --- |
| `ELIGIBLE` | Will be repaired |
| `ALREADY_FORMATTED`, `NO_FORMAT_CHANGE` | Nothing to do |
| `EDITED_OR_SOURCE_DIFFERS`, `EDITED_OR_DELETED_COMMENT` | Edited since the import, or the file is a different one |
| `AMBIGUOUS_COMMENT`, `COMMENT_NOT_FOUND_OR_EDITED` | The comment cannot be matched with certainty |
| `SOURCE_MISSING_OR_KEY_MISMATCH`, `NO_MATCHING_IMPORT_PROVENANCE` | The task cannot be matched with the file |
| `DELETED_TASK` | The task was deleted |

## Rules and limits

- The project must be an active Scrum project that was imported from Jira.
- The CSV file can be at most 10 MB.
- Only the text of descriptions and comments changes. Status, people, dates and history stay the same, and nobody is notified.
- Formatting that Sprintory does not support stays as plain text.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/projects/{projectId}/jira-format-repair/preview` | Show what would be repaired |
| `POST /api/v1/projects/{projectId}/jira-format-repair` | Run the repair |

Example: run the repair with `curl`, after a preview.

```bash
curl -b cookies.txt \
  -F "csv=@issues.csv" \
  -F "planToken=<token from the preview>" \
  -F "confirmation=REPAIR" \
  http://localhost:8080/api/v1/projects/12/jira-format-repair
```

The endpoints and fields are in the [Jira import reference](reference/api/jira-import.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | The file, token or confirmation is wrong, or something changed since the preview. Start again with a preview |
| 403 | `ACCESS_DENIED` | You are not a Project Manager, or the repair is turned off on this server |
| 404 | `RESOURCE_NOT_FOUND` | The project does not exist, or you cannot see it |

## Before a real repair

1. Make a backup of the database, and try the repair on a copy first.
2. Choose a time when nobody is working in the project.
3. Set `SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED=true` and restart the backend. The import itself can stay turned off.
4. Preview, repair and check some of the tasks, especially tables and lists.
5. Set the variable back to `false` and restart.

Do not run the import again to correct texts; it does not change existing tasks.

## For developers

- **Where the rules are:** [JiraFormatRepairService](../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java), with the endpoints in [JiraFormatRepairController](../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraFormatRepairController.java).
- **Safety:** the plan is calculated again under the project lock and compared with the token. Every update also checks that the old text is still the same.
- **Fields:** see the [Jira import DTOs](reference/dto/jiraimport.md).

**Related guides:** [Jira import](jira-import-docs.md) · [Rich text and mentions](mentions-docs.md)
