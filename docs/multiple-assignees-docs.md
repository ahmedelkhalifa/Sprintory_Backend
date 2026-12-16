# Sprintory — Multiple task assignees (SPR-184)

**Status:** backend and frontend implementation prepared; full Maven/PostgreSQL and browser verification required before merge. **Applies to:** task and subtask creation, editing, reads, filters, My Work, calendar, workload and reporting. **Related:** [Tasks](./tasks-docs.md), [Schedule](./schedule-docs.md), [Reports](./reports-docs.md), [Notifications](./notifications-docs.md), [API conventions](./api-conventions.md).

## 1. Overview

A task or subtask may have zero or more equal assignees. Only current project members can be selected; existing edit permissions and read-only rules are unchanged. No primary assignee. Parent and subtask assignments are independent. The existing Jira import remains single-person and imports that person as a singleton set (no new Jira UI or mapping). Time logging is unchanged.

## 2. Endpoints and bodies

Existing `/api/v1/projects/{projectId}/tasks` and nested subtask endpoints, cookie authentication and `EDIT_TASKS` for writes. The task response adds `assigneeIds`, sorted numeric IDs, never null. Existing `assigneeId` is a deprecated compatibility projection (lowest ID or null), not a primary owner. New frontend must use the array. Create and PATCH support:

```json
{"title":"Implement login","assigneeIds":[7,12]}
```

```json
{"assigneeIds":[]}
```

The array replaces the entire set; empty clears all. On PATCH omitted/null preserves. Duplicate IDs count once; null/non-positive entries are invalid, and any ID outside the project refuses the entire write. Legacy `assigneeId` sets a singleton; `clearAssignee: true` clears all. Do not combine a list with a legacy ID or a true clear flag. Existing responses/status codes are unchanged (validation 400, access 401/403/404, project/workspace read-only 409). Use the API's response as the source of truth; send the complete selected set once per edit.

## 3. Filtering and related views

- Existing `assigneeId`/`assigneeIds` filters match any assigned person. With `includeSubtaskAssignees`, matching either the parent or a live child includes the parent once. Pagination is not multiplied by joins.
- My Work and each personal iCal feed include tasks for every assignee. Workload counts each open assigned task for each person, without splitting points. Project-wide task/point counts count a task once; per-assignee progress groups overlap intentionally. Timeline filters match any assignee. Sprint report, handover export and retro action references retain legacy fields and add full assignee data.
- Newly added people get the existing assignment notification and automatic watcher behaviour; retained or removed assignees receive no new assignment notification. Task-unblocked notifications reach all assignees. Task history stores the whole set of display names. A multi-assignee GitHub automatic move is attributed to GitHub rather than arbitrarily to one of the people.
- Removing a project/workspace member or deleting a user removes only that person's links, including from soft-deleted tasks; other assignees remain. Database foreign keys enforce membership. Restoring a task restores only still-valid assignments.

## 4. Frontend

Use multi-select on task creation and on task/subtask details; show the selected set, allow adding/removing people and clearing it. Board and backlog display avatar groups. Use IDs for equality and filtering, not names. Continue to show unassigned when the array is empty. For a mixed-version read only, fall back to the legacy field when the array is absent. Do not send both formats. Use normal error handling and reload on success.

## 5. Slack integration

The supplied baseline does not contain Slack. `TaskAssigned` carries `initialAssignment` and `firstInChange` so the Slack listener can ignore initial assignment events and publish one update per assignment edit, while the bell still receives one event per newly added person. Apply the separate Slack compatibility patch after merging both features; check the existing Slack listener and run its tests.

## 6. Migration and verification

V33 creates the assignment relation, migrates valid old assignments (including soft-deleted tasks), and removes the old column. Invalid assignments to former members are not retained. V32 is SPR-179; V34 is project files (feedback fixes) and Slack follows from V35. Apply migrations in that order, coordinate with parallel developers and deploy backend and frontend together. The migration also connects assignment-table changes to SPR-179 if its trigger function is installed.

Run full Maven clean verify, frontend npm test/build, and verify with two members: create, edit, clear, reject foreign IDs, filter each member, verify one task/point total and both workload counts, remove a member, restore a deleted task, verify notification/history and calendar visibility. Verify board/backlog and subtask rendering in Scrum and Kanban.
