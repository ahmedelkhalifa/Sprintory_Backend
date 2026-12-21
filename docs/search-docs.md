# Universal search

Universal search uses a project/workspace-scoped native UNION ALL search projection and returns only results visible to the requesting user. Query, type/scope and page arguments are in the controller reference. Search can locate workspace, team, project and work entities according to their respective visibility rules, not global database contents. Unscoped search excludes archived projects and native queries must explicitly exclude deleted rows.

Search result IDs/labels are navigation hints: opening the linked resource rechecks authorization. A workspace administrator's management visibility must not leak private task or project content. Keep search predicates in sync with WorkspaceAccess, ProjectAccess and team visibility when changing permissions. Avoid one query per result; alias every UNION branch consistently. Do not put secret links, emails or storage keys into search responses.

## Implementation reference

- REST: [Search](reference/api/search.md).
- [search DTOs and enums](reference/dto/search.md).
- [UniversalSearchController](../src/main/java/team/sprintory_backend/search/controllers/UniversalSearchController.java).
- [UniversalSearchRepository](../src/main/java/team/sprintory_backend/search/repositories/UniversalSearchRepository.java).
- Related: [roles-docs](roles-docs.md), [workspaces-docs](workspaces-docs.md), [tasks-docs](tasks-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
