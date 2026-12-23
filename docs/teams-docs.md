# Workspace teams

Teams group existing workspace members; they are scoped to a workspace and must not be used to grant access to data in another tenant. The team service is the source of visibility and mutation checks. Workspace administrators manage teams and their membership, and ordinary users see only teams they belong to; team deletion removes team links, not workspace/project membership. Project membership is distinct from team membership: adding a team to a project operates through ProjectService, not a dynamic replacement for project role checks. Mentions expand a team only to members who also belong to the relevant project.

The REST reference covers list/search, get, create, rename, delete, member list, addition and removal. IDs must be scoped to the owning workspace before reads or writes. Removing a team member does not make them leave the workspace; removing a workspace member cleans their team links. Exercise duplicate names, invalid cross-workspace user IDs, archive gating and non-member access tests.

## Implementation reference

- REST: [Teams](reference/api/teams.md).
- [team DTOs and enums](reference/dto/team.md).
- [TeamService](../src/main/java/team/sprintory_backend/team/services/TeamService.java).
- [WorkspaceAccess](../src/main/java/team/sprintory_backend/workspace/services/WorkspaceAccess.java).
- Related: [workspaces-docs](workspaces-docs.md), [projects-docs](projects-docs.md), [mentions-docs](mentions-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
