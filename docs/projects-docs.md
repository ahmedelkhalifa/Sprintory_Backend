# Project configuration and membership

## Creating and reading projects
Project creation uses the workspace membership/role checks and initializes the board with the selected template in the same transaction. The template is immutable: SCRUM supports Project Manager, Product Owner, Scrum Master, Developer (MEMBER) and Viewer; KANBAN supports Project Manager, Member and Viewer. Project keys are uppercase, unique inside a workspace, immutable, and form the prefix for generated task keys.

ProjectAccess checks actual workspace membership and then project membership or workspace admin visibility. A workspace admin can manage a project without being a member but does not automatically see work. The response exposes effective permissions and lifecycle state. A board read can also be performed with CONFIGURE_BOARD, so column metadata/counts are not equivalent to access to task details.

## Members and settings
Use the members, team-addition and role endpoints instead of mutating the join tables. Workspace users must be eligible to join; roles combine their permissions, Viewer cannot be combined, and the template must offer every selected role. The last Project Manager cannot be removed or have the role removed; serialize this check under the project row lock. Settings are gated by EDIT_SETTINGS. Project/workspace lifecycle restrictions apply to writes.

The normal list excludes archived projects unless explicitly requested; completed projects are included. Project lifecycle is separate from task status and sprint state. See the lifecycle guide for completion, archive/restore/reopen and handover.

## Implementation reference

- REST: [Projects](reference/api/projects.md).
- [project DTOs and enums](reference/dto/project.md).
- [ProjectService](../src/main/java/team/sprintory_backend/project/services/ProjectService.java).
- [ProjectAccess](../src/main/java/team/sprintory_backend/project/services/ProjectAccess.java).
- [ProjectTemplate](../src/main/java/team/sprintory_backend/project/models/ProjectTemplate.java).
- [ProjectRole](../src/main/java/team/sprintory_backend/project/models/ProjectRole.java).
- [ProjectBoardStrategies](../src/main/java/team/sprintory_backend/project/strategy/ProjectBoardStrategies.java).
- Related: [roles-docs](roles-docs.md), [board-docs](board-docs.md), [project-lifecycle-docs](project-lifecycle-docs.md), [workspaces-docs](workspaces-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
