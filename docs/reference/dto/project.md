# project — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## CharterGoalOrderRequest

Record — [team.sprintory_backend.project.charter.dto.CharterGoalOrderRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalOrderRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `goalIds` | `List<@NotNull Long>` | `@NotNull` |

## CharterGoalRequest

Record — [team.sprintory_backend.project.charter.dto.CharterGoalRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `title` | `String` | `@NotBlank @Size(max = 200)` |
| `successMeasure` | `String` | `@Size(max = 1000)` |

## CharterGoalResponse

Record — [team.sprintory_backend.project.charter.dto.CharterGoalResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterGoalResponse.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `title` | `String` | — |
| `successMeasure` | `String` | — |
| `order` | `int` | — |

## CharterHistoryResponse

Record — [team.sprintory_backend.project.charter.dto.CharterHistoryResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterHistoryResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `actorId` | `Long` | — |
| `actorName` | `String` | — |
| `occurredAt` | `Instant` | — |
| `changeType` | `CharterChangeType` | — |
| `oldValue` | `String` | — |
| `newValue` | `String` | — |

## CharterResponse

Record — [team.sprintory_backend.project.charter.dto.CharterResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `canEdit` | `boolean` | — |
| `readOnly` | `boolean` | — |
| `inScope` | `String` | — |
| `outOfScope` | `String` | — |
| `goals` | `List<CharterGoalResponse>` | — |
| `stakeholders` | `List<CharterStakeholderResponse>` | — |

## CharterScopeRequest

Record — [team.sprintory_backend.project.charter.dto.CharterScopeRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterScopeRequest.java#L4).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `inScope` | `String` | — |
| `outOfScope` | `String` | — |

## CharterStakeholderRequest

Record — [team.sprintory_backend.project.charter.dto.CharterStakeholderRequest](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderRequest.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 200)` |
| `organization` | `String` | `@Size(max = 200)` |
| `projectRole` | `String` | `@Size(max = 100)` |
| `interest` | `StakeholderLevel` | — |
| `influence` | `StakeholderLevel` | — |
| `contactEmail` | `String` | `@Email @Size(max = 254)` |
| `linkedUserId` | `Long` | — |

## CharterStakeholderResponse

Record — [team.sprintory_backend.project.charter.dto.CharterStakeholderResponse](../../../src/main/java/team/sprintory_backend/project/charter/dto/CharterStakeholderResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `organization` | `String` | — |
| `projectRole` | `String` | — |
| `interest` | `StakeholderLevel` | — |
| `influence` | `StakeholderLevel` | — |
| `contactEmail` | `String` | — |
| `linkedUserId` | `Long` | — |
| `linkedUserName` | `String` | — |

## CharterChangeType

Enum — [team.sprintory_backend.project.charter.models.CharterChangeType](../../../src/main/java/team/sprintory_backend/project/charter/models/CharterChangeType.java#L3).

Values: `GOAL_ADDED`, `GOAL_UPDATED`, `GOAL_DELETED`, `GOALS_REORDERED`, `IN_SCOPE_CHANGED`, `OUT_OF_SCOPE_CHANGED`.

## StakeholderLevel

Enum — [team.sprintory_backend.project.charter.models.StakeholderLevel](../../../src/main/java/team/sprintory_backend/project/charter/models/StakeholderLevel.java#L3).

Values: `LOW`, `MEDIUM`, `HIGH`.

## ActiveSprintSummary

Record — [team.sprintory_backend.project.dto.ActiveSprintSummary](../../../src/main/java/team/sprintory_backend/project/dto/ActiveSprintSummary.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `goal` | `String` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `daysLeft` | `int` | — |
| `overdue` | `boolean` | — |
| `totalPoints` | `int` | — |
| `donePoints` | `int` | — |

## AddProjectMembersRequest

Record — [team.sprintory_backend.project.dto.AddProjectMembersRequest](../../../src/main/java/team/sprintory_backend/project/dto/AddProjectMembersRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userIds` | `List<@NotNull Long>` | `@NotEmpty @Size(max = 100)` |

## AddTeamToProjectRequest

Record — [team.sprintory_backend.project.dto.AddTeamToProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/AddTeamToProjectRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `teamId` | `Long` | `@NotNull` |

## ArchiveProjectRequest

Record — [team.sprintory_backend.project.dto.ArchiveProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/ArchiveProjectRequest.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `reason` | `String` | `@Size(max = 1000)` |

## CompleteProjectRequest

Record — [team.sprintory_backend.project.dto.CompleteProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/CompleteProjectRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `openTasks` | `OpenTasks` | `@NotNull` |
| `lessonsLearned` | `String` | `@Size(max = 10000)` |

## CompleteProjectRequest.OpenTasks

Enum — [team.sprintory_backend.project.dto.CompleteProjectRequest.OpenTasks](../../../src/main/java/team/sprintory_backend/project/dto/CompleteProjectRequest.java#L7).

Values: `LEAVE_OPEN`, `CLOSE_AS_WONT_DO`.

## CreateBoardColumnRequest

Record — [team.sprintory_backend.project.dto.CreateBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/CreateBoardColumnRequest.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |
| `category` | `BoardColumnCategory` | `@NotNull` |
| `afterColumnId` | `Long` | `@Positive` |

## CreateProjectRequest

Record — [team.sprintory_backend.project.dto.CreateProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/CreateProjectRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |
| `key` | `String` | `@NotBlank @Pattern(regexp = "^\\s*[A-Za-z][A-Za-z0-9]{1,9}\\s*$", message = "must be 2 to 10 letters or digits, starting with a letter")` |
| `template` | `ProjectTemplate` | `@NotNull` |
| `description` | `String` | — |

## DeleteBoardColumnRequest

Record — [team.sprintory_backend.project.dto.DeleteBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/DeleteBoardColumnRequest.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `targetColumnId` | `Long` | `@Positive` |
| `confirmOpenSubtasks` | `Boolean` | — |

Constructor handling: [line 12](../../../src/main/java/team/sprintory_backend/project/dto/DeleteBoardColumnRequest.java#L12), [line 17](../../../src/main/java/team/sprintory_backend/project/dto/DeleteBoardColumnRequest.java#L17).

## ProjectBoardColumnResponse

Record — [team.sprintory_backend.project.dto.ProjectBoardColumnResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardColumnResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `position` | `int` | — |
| `wipLimit` | `Integer` | — |
| `category` | `BoardColumnCategory` | — |
| `taskCount` | `long` | — |
| `wipExceeded` | `boolean` | — |
| `subtaskCount` | `long` | — |
| `sprintTaskCount` | `Long` | — |
| `sprintSubtaskCount` | `Long` | — |

Constructor handling: [line 15](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardColumnResponse.java#L15), [line 19](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardColumnResponse.java#L19).

## ProjectBoardResponse

Record — [team.sprintory_backend.project.dto.ProjectBoardResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L11).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `template` | `ProjectTemplate` | — |
| `backlogEnabled` | `boolean` | — |
| `sprintsEnabled` | `boolean` | — |
| `wipLimitsEnabled` | `boolean` | — |
| `activeSprintId` | `Long` | — |
| `columns` | `List<ProjectBoardColumnResponse>` | — |
| `activeSprint` | `ActiveSprintSummary` | — |

Constructor handling: [line 16](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L16), [line 21](../../../src/main/java/team/sprintory_backend/project/dto/ProjectBoardResponse.java#L21).

## ProjectClosureSummary

Record — [team.sprintory_backend.project.dto.ProjectClosureSummary](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `projectId` | `Long` | — |
| `projectKey` | `String` | — |
| `projectName` | `String` | — |
| `template` | `ProjectTemplate` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `completedAt` | `Instant` | — |
| `completedById` | `Long` | — |
| `completedBy` | `String` | — |
| `openTasks` | `CompleteProjectRequest.OpenTasks` | — |
| `lessonsLearned` | `String` | — |
| `members` | `List<Member>` | — |
| `deliveredTasks` | `long` | — |
| `notDeliveredTasks` | `long` | — |
| `deliveredSubtasks` | `long` | — |
| `notDeliveredSubtasks` | `long` | — |
| `tasks` | `List<TaskResult>` | — |
| `sprints` | `List<SprintResult>` | — |
| `averageVelocity` | `Double` | — |
| `averageOf` | `int` | — |

## ProjectClosureSummary.Member

Record — [team.sprintory_backend.project.dto.ProjectClosureSummary.Member](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `roles` | `Set<ProjectRole>` | — |

## ProjectClosureSummary.Saved

Record — [team.sprintory_backend.project.dto.ProjectClosureSummary.Saved](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `summary` | `ProjectClosureSummary` | — |

## ProjectClosureSummary.SprintResult

Record — [team.sprintory_backend.project.dto.ProjectClosureSummary.SprintResult](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L20).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |
| `status` | `SprintStatus` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `completedAt` | `Instant` | — |
| `committedPoints` | `Integer` | — |
| `completedPoints` | `Integer` | — |

## ProjectClosureSummary.TaskResult

Record — [team.sprintory_backend.project.dto.ProjectClosureSummary.TaskResult](../../../src/main/java/team/sprintory_backend/project/dto/ProjectClosureSummary.java#L18).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |
| `parentTaskId` | `Long` | — |
| `status` | `String` | — |
| `delivered` | `boolean` | — |
| `closedAsWontDo` | `boolean` | — |

## ProjectMemberResponse

Record — [team.sprintory_backend.project.dto.ProjectMemberResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectMemberResponse.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `firstName` | `String` | — |
| `lastName` | `String` | — |
| `email` | `String` | — |
| `roles` | `Set<ProjectRole>` | — |

## ProjectResponse

Record — [team.sprintory_backend.project.dto.ProjectResponse](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L17).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `workspaceId` | `Long` | — |
| `name` | `String` | — |
| `key` | `String` | — |
| `description` | `String` | — |
| `template` | `ProjectTemplate` | — |
| `roles` | `Set<ProjectRole>` | — |
| `permissions` | `Set<ProjectPermission>` | — |
| `sprintLengthDays` | `int` | — |
| `status` | `ProjectLifecycleState` | — |
| `readOnly` | `boolean` | — |
| `closedAt` | `Instant` | — |
| `archivedFrom` | `ProjectLifecycleState` | — |
| `archiveReason` | `String` | — |
| `archivedAt` | `Instant` | — |

Constructor handling: [line 22](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L22), [line 28](../../../src/main/java/team/sprintory_backend/project/dto/ProjectResponse.java#L28).

## ReorderBoardColumnsRequest

Record — [team.sprintory_backend.project.dto.ReorderBoardColumnsRequest](../../../src/main/java/team/sprintory_backend/project/dto/ReorderBoardColumnsRequest.java#L9).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `columnIds` | `List<@NotNull @Positive Long>` | `@NotEmpty` |

## SetProjectRolesRequest

Record — [team.sprintory_backend.project.dto.SetProjectRolesRequest](../../../src/main/java/team/sprintory_backend/project/dto/SetProjectRolesRequest.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `roles` | `Set<@NotNull ProjectRole>` | `@NotNull` |

## UpdateBoardColumnRequest

Record — [team.sprintory_backend.project.dto.UpdateBoardColumnRequest](../../../src/main/java/team/sprintory_backend/project/dto/UpdateBoardColumnRequest.java#L8).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@Size(max = 100)` |
| `category` | `BoardColumnCategory` | — |
| `wipLimit` | `Integer` | `@Positive` |
| `clearWipLimit` | `Boolean` | — |

## UpdateProjectRequest

Record — [team.sprintory_backend.project.dto.UpdateProjectRequest](../../../src/main/java/team/sprintory_backend/project/dto/UpdateProjectRequest.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `name` | `String` | `@Size(max = 100) @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank")` |
| `description` | `String` | — |
| `sprintLengthDays` | `Integer` | `@Min(2) @Max(90)` |

Constructor handling: [line 17](../../../src/main/java/team/sprintory_backend/project/dto/UpdateProjectRequest.java#L17).

## HandoverResponse

Record — [team.sprintory_backend.project.handover.HandoverResponse](../../../src/main/java/team/sprintory_backend/project/handover/HandoverResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `UUID` | — |
| `projectId` | `Long` | — |
| `closureSummaryId` | `Long` | — |
| `requestedBy` | `Long` | — |
| `status` | `String` | — |
| `requestedAt` | `Instant` | — |
| `readyAt` | `Instant` | — |
| `expiresAt` | `Instant` | — |
| `sizeBytes` | `Long` | — |
| `error` | `String` | — |
| `downloadUrl` | `String` | — |

## BoardColumnCategory

Enum — [team.sprintory_backend.project.models.BoardColumnCategory](../../../src/main/java/team/sprintory_backend/project/models/BoardColumnCategory.java#L4).

Values: `TODO`, `IN_PROGRESS`, `DONE`.

## ProjectLifecycleState

Enum — [team.sprintory_backend.project.models.ProjectLifecycleState](../../../src/main/java/team/sprintory_backend/project/models/ProjectLifecycleState.java#L4).

Values: `ACTIVE`, `COMPLETED`, `ARCHIVED`.

## ProjectPermission

Enum — [team.sprintory_backend.project.models.ProjectPermission](../../../src/main/java/team/sprintory_backend/project/models/ProjectPermission.java#L12).

Values: `VIEW_PROJECT`, `VIEW_WORK`, `EDIT_SETTINGS`, `ARCHIVE_PROJECT`, `MANAGE_MEMBERS`, `MANAGE_ROLES`, `CONFIGURE_BOARD`, `MANAGE_BACKLOG`, `MANAGE_SPRINTS`, `CANCEL_SPRINTS`, `EDIT_TASKS`, `COMMENT`, `MODERATE_COMMENTS`, `EDIT_CHARTER`, `LOG_TIME`, `TIME_VIEW_ALL`, `RETRO_MANAGE`, `RETRO_CONTRIBUTE`, `DEPENDENCY_MANAGE`, `MILESTONE_MANAGE`, `MILESTONE_LINK`, `ALLOCATION_MANAGE`, `ALLOCATION_VIEW_ALL`, `ALLOCATION_VIEW_OWN`, `INTEGRATION_MANAGE`, `CALENDAR_FEED`.

## ProjectRole

Enum — [team.sprintory_backend.project.models.ProjectRole](../../../src/main/java/team/sprintory_backend/project/models/ProjectRole.java#L19).

Values: `PROJECT_MANAGER`, `PRODUCT_OWNER`, `SCRUM_MASTER`, `MEMBER`, `VIEWER`.

## ProjectTemplate

Enum — [team.sprintory_backend.project.models.ProjectTemplate](../../../src/main/java/team/sprintory_backend/project/models/ProjectTemplate.java#L13).

Values: `SCRUM`, `KANBAN`.
