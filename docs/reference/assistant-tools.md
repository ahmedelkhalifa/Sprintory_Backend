# Assistant tools and proposal handlers

These are source declarations, not authorization grants. Registry availability and the normal domain services enforce permissions, membership and lifecycle. Some management tools derive metadata through their base handler. Input and item types link to handler source; do not treat tool outputs as permission to execute a write.

| Implementation | Tool name / action type | Declared permission | Input / item type |
| --- | --- | --- | --- |
| [AddCommentAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/AddCommentAction.java#L18) | `inherited / see source` / `"ADD_COMMENT"` | `inherited / see source` | `inherited / see source` / `Item.class` |
| [CreateSubtasksAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/CreateSubtasksAction.java#L18) | `inherited / see source` / `"CREATE_SUBTASKS"` | `inherited / see source` | `inherited / see source` / `Item.class` |
| [CreateTasksAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/CreateTasksAction.java#L19) | `inherited / see source` / `"CREATE_TASKS"` | `inherited / see source` | `inherited / see source` / `Item.class` |
| [UpdateTasksAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/UpdateTasksAction.java#L28) | `inherited / see source` / `"UPDATE_TASKS"` | `inherited / see source` | `inherited / see source` / `Item.class` |
| [AddColumnAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddColumnAction.java#L18) | `"add_board_column"` / `"ADD_BOARD_COLUMN"` | `ProjectPermission.CONFIGURE_BOARD` | `Input.class` / `Item.class` |
| [AddDependencyAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddDependencyAction.java#L16) | `"add_dependency"` / `"ADD_DEPENDENCY"` | `ProjectPermission.DEPENDENCY_MANAGE` | `Input.class` / `Item.class` |
| [AddMemberAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddMemberAction.java#L16) | `"add_project_members"` / `"ADD_PROJECT_MEMBERS"` | `ProjectPermission.MANAGE_MEMBERS` | `Input.class` / `Item.class` |
| [AddRetroCardAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddRetroCardAction.java#L19) | `"add_retro_cards"` / `"ADD_RETRO_CARDS"` | `ProjectPermission.RETRO_CONTRIBUTE` | `Input.class` / `Item.class` |
| [ArchiveProjectAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ArchiveProjectAction.java#L18) | `"archive_project"` / `"ARCHIVE_PROJECT"` | `ProjectPermission.ARCHIVE_PROJECT` | `Input.class` / `Item.class` |
| [CancelSprintAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CancelSprintAction.java#L17) | `"cancel_sprint"` / `"CANCEL_SPRINT"` | `ProjectPermission.CANCEL_SPRINTS` | `Input.class` / `Item.class` |
| [ChangeRolesAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ChangeRolesAction.java#L17) | `"set_project_roles"` / `"SET_PROJECT_ROLES"` | `ProjectPermission.MANAGE_ROLES` | `Input.class` / `Item.class` |
| [CloseRetroAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseRetroAction.java#L16) | `"close_retro"` / `"CLOSE_RETRO"` | `ProjectPermission.RETRO_MANAGE` | `Input.class` / `Item.class` |
| [CloseSprintAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseSprintAction.java#L21) | `"close_sprint"` / `"CLOSE_SPRINT"` | `ProjectPermission.MANAGE_SPRINTS` | `Input.class` / `Item.class` |
| [CompleteProjectAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CompleteProjectAction.java#L19) | `"complete_project"` / `"COMPLETE_PROJECT"` | `ProjectPermission.ARCHIVE_PROJECT` | `Input.class` / `Item.class` |
| [CreateAllocationAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateAllocationAction.java#L19) | `"create_allocation"` / `"CREATE_ALLOCATION"` | `ProjectPermission.ALLOCATION_MANAGE` | `Input.class` / `Item.class` |
| [CreateMilestoneAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateMilestoneAction.java#L18) | `"create_milestone"` / `"CREATE_MILESTONE"` | `ProjectPermission.MILESTONE_MANAGE` | `Input.class` / `Item.class` |
| [CreateRetroActionAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateRetroActionAction.java#L17) | `"create_retro_actions"` / `"CREATE_RETRO_ACTIONS"` | `ProjectPermission.RETRO_MANAGE` | `Input.class` / `Item.class` |
| [DeleteColumnAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteColumnAction.java#L18) | `"delete_board_column"` / `"DELETE_BOARD_COLUMN"` | `ProjectPermission.CONFIGURE_BOARD` | `Input.class` / `Item.class` |
| [DeleteMilestoneAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteMilestoneAction.java#L15) | `"delete_milestone"` / `"DELETE_MILESTONE"` | `ProjectPermission.MILESTONE_MANAGE` | `Input.class` / `Item.class` |
| [DeleteTaskAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTaskAction.java#L15) | `"delete_task"` / `"DELETE_TASK"` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `Item.class` |
| [DeleteTimeAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTimeAction.java#L15) | `"delete_time"` / `"DELETE_TIME"` | `ProjectPermission.LOG_TIME` | `Input.class` / `Item.class` |
| [EditAllocationAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditAllocationAction.java#L18) | `"edit_allocation"` / `"EDIT_ALLOCATION"` | `ProjectPermission.ALLOCATION_MANAGE` | `Input.class` / `Item.class` |
| [EditColumnAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditColumnAction.java#L18) | `"edit_board_column"` / `"EDIT_BOARD_COLUMN"` | `ProjectPermission.CONFIGURE_BOARD` | `Input.class` / `Item.class` |
| [EditMilestoneAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditMilestoneAction.java#L18) | `"edit_milestone"` / `"EDIT_MILESTONE"` | `ProjectPermission.MILESTONE_MANAGE` | `Input.class` / `Item.class` |
| [EditSprintAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditSprintAction.java#L18) | `"edit_sprint"` / `"EDIT_SPRINT"` | `ProjectPermission.MANAGE_SPRINTS` | `Input.class` / `Item.class` |
| [EditTimeAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditTimeAction.java#L18) | `"edit_time"` / `"EDIT_TIME"` | `ProjectPermission.LOG_TIME` | `Input.class` / `Item.class` |
| [LinkMilestoneAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LinkMilestoneAction.java#L17) | `"link_milestone_tasks"` / `"LINK_MILESTONE_TASKS"` | `ProjectPermission.MILESTONE_LINK` | `Input.class` / `Item.class` |
| [LogTimeAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LogTimeAction.java#L18) | `"log_time"` / `"LOG_TIME"` | `ProjectPermission.LOG_TIME` | `Input.class` / `Item.class` |
| [ManagementBatchAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ManagementBatchAction.java#L38) | `"management_batch"` / `"MANAGEMENT_BATCH"` | `ProjectPermission.VIEW_WORK` | `Input.class` / `Item.class` |
| [MoveSprintTasksAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/MoveSprintTasksAction.java#L17) | `"move_sprint_tasks"` / `"MOVE_SPRINT_TASKS"` | `ProjectPermission.MANAGE_SPRINTS` | `Input.class` / `Item.class` |
| [OpenRetroAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/OpenRetroAction.java#L20) | `"open_retro"` / `"OPEN_RETRO"` | `ProjectPermission.RETRO_MANAGE` | `Input.class` / `Item.class` |
| [PlanSprintAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/PlanSprintAction.java#L21) | `"plan_sprint"` / `"PLAN_SPRINT"` | `ProjectPermission.MANAGE_SPRINTS` | `Input.class` / `Item.class` |
| [RemoveDependencyAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveDependencyAction.java#L15) | `"remove_dependency"` / `"REMOVE_DEPENDENCY"` | `ProjectPermission.DEPENDENCY_MANAGE` | `Input.class` / `Item.class` |
| [RemoveMemberAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveMemberAction.java#L17) | `"remove_project_member"` / `"REMOVE_PROJECT_MEMBER"` | `ProjectPermission.MANAGE_MEMBERS` | `Input.class` / `Item.class` |
| [ReopenProjectAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReopenProjectAction.java#L18) | `"reopen_project"` / `"REOPEN_PROJECT"` | `ProjectPermission.ARCHIVE_PROJECT` | `Input.class` / `Item.class` |
| [ReorderBacklogAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderBacklogAction.java#L19) | `"reorder_backlog"` / `"REORDER_BACKLOG"` | `ProjectPermission.MANAGE_BACKLOG` | `Input.class` / `Item.class` |
| [ReorderColumnsAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderColumnsAction.java#L17) | `"reorder_board_columns"` / `"REORDER_BOARD_COLUMNS"` | `ProjectPermission.CONFIGURE_BOARD` | `Input.class` / `Item.class` |
| [RestoreMilestoneAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreMilestoneAction.java#L15) | `"restore_milestone"` / `"RESTORE_MILESTONE"` | `ProjectPermission.MILESTONE_MANAGE` | `Input.class` / `Item.class` |
| [RestoreTaskAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreTaskAction.java#L15) | `"restore_task"` / `"RESTORE_TASK"` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `Item.class` |
| [StartSprintAction](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/StartSprintAction.java#L18) | `"start_sprint"` / `"START_SPRINT"` | `ProjectPermission.MANAGE_SPRINTS` | `Input.class` / `Item.class` |
| [FindDeletedMilestonesTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedMilestonesTool.java#L17) | `"find_deleted_milestones"` / `inherited / see source` | `ProjectPermission.MILESTONE_MANAGE` | `Input.class` / `inherited / see source` |
| [FindDeletedTasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedTasksTool.java#L17) | `"find_deleted_tasks"` / `inherited / see source` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `inherited / see source` |
| [FindMemberTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindMemberTool.java#L17) | `"find_member"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [FindWorkspaceMembersTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindWorkspaceMembersTool.java#L17) | `"find_workspace_members"` / `inherited / see source` | `ProjectPermission.MANAGE_MEMBERS` | `Input.class` / `inherited / see source` |
| [GetBoardTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetBoardTool.java#L22) | `"get_board"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [GetBurndownTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetBurndownTool.java#L21) | `"get_burndown"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetProgressReportTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetProgressReportTool.java#L19) | `"get_progress_report"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetProjectContextTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetProjectContextTool.java#L25) | `"get_project_context"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [GetRetrospectiveTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetRetrospectiveTool.java#L17) | `"get_retrospective"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetScheduleConflictsTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetScheduleConflictsTool.java#L24) | `"get_schedule_conflicts"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetSprintTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetSprintTool.java#L20) | `"get_sprint"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetSuggestedPrioritiesTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetSuggestedPrioritiesTool.java#L20) | `"get_suggested_priorities"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetTaskDependenciesTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTaskDependenciesTool.java#L25) | `"get_task_dependencies"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetTaskTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTaskTool.java#L33) | `"get_task"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetTimeReportTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTimeReportTool.java#L21) | `"get_time_report"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetVelocityTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetVelocityTool.java#L19) | `"get_velocity"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [GetWorkloadTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetWorkloadTool.java#L19) | `"get_workload"` / `inherited / see source` | `ProjectPermission.ALLOCATION_VIEW_OWN` | `Input.class` / `inherited / see source` |
| [ListInsightsTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListInsightsTool.java#L22) | `"list_insights"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [ListMembersTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListMembersTool.java#L22) | `"list_members"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [ListMilestonesTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListMilestonesTool.java#L19) | `"list_milestones"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [ListOwnTimeEntriesTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListOwnTimeEntriesTool.java#L15) | `"list_own_time_entries"` / `inherited / see source` | `ProjectPermission.LOG_TIME` | `Input.class` / `inherited / see source` |
| [ListProjectAllocationsTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListProjectAllocationsTool.java#L13) | `"list_project_allocations"` / `inherited / see source` | `ProjectPermission.ALLOCATION_MANAGE` | `NoInput.class` / `inherited / see source` |
| [ListSprintsTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListSprintsTool.java#L24) | `"list_sprints"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [ListTasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListTasksTool.java#L25) | `"list_tasks"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [RisksAndBottlenecksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/RisksAndBottlenecksTool.java#L10) | `"risks_and_bottlenecks"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `NoInput.class` / `inherited / see source` |
| [SearchTasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/SearchTasksTool.java#L23) | `"search_tasks"` / `inherited / see source` | `ProjectPermission.VIEW_WORK` | `Input.class` / `inherited / see source` |
| [AddCommentTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/AddCommentTool.java#L21) | `"add_comment"` / `inherited / see source` | `ProjectPermission.COMMENT` | `Input.class` / `inherited / see source` |
| [CreateSubtasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateSubtasksTool.java#L23) | `"create_subtasks"` / `inherited / see source` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `inherited / see source` |
| [CreateTasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateTasksTool.java#L22) | `"create_tasks"` / `inherited / see source` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `inherited / see source` |
| [UpdateTasksTool](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/UpdateTasksTool.java#L28) | `"update_tasks"` / `inherited / see source` | `ProjectPermission.EDIT_TASKS` | `Input.class` / `inherited / see source` |

## Input and item declarations

Fields below are the typed Java records exposed as tool schemas or persisted proposal items. Optional model inputs use `@ToolParam(required = false)`; validation annotations and service checks also apply. Type names are Java declarations, not JSON literal names. Do not submit a write tool as an HTTP endpoint.

### AddCommentAction

**AddCommentAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/AddCommentAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `body` | `String` | — |

### CreateSubtasksAction

**CreateSubtasksAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/CreateSubtasksAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `parentTaskId` | `Long` | — |
| `title` | `String` | — |
| `description` | `String` | — |
| `assigneeIds` | `List<Long>` | — |
| `statusId` | `Long` | — |
| `estimateMinutes` | `Integer` | — |
| `labels` | `List<String>` | — |

### CreateTasksAction

**CreateTasksAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/CreateTasksAction.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `title` | `String` | — |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `description` | `String` | — |
| `assigneeIds` | `List<Long>` | — |
| `estimate` | `Integer` | — |
| `labels` | `List<String>` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |

### UpdateTasksAction

**UpdateTasksAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/UpdateTasksAction.java#L36).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | — |
| `title` | `String` | — |
| `type` | `TaskType` | — |
| `priority` | `TaskPriority` | — |
| `statusId` | `Long` | — |
| `description` | `String` | — |
| `assigneeIds` | `List<Long>` | — |
| `estimate` | `Integer` | — |
| `estimateMinutes` | `Integer` | — |
| `labels` | `List<String>` | — |
| `startDate` | `LocalDate` | — |
| `dueDate` | `LocalDate` | — |
| `sprintId` | `Long` | — |
| `milestoneId` | `Long` | — |
| `clear` | `Set<Clear>` | — |

### AddColumnAction

**AddColumnAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddColumnAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**AddColumnAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddColumnAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank` |
| `category` | `BoardColumnCategory` | `@NotNull` |
| `afterColumnId` | `Long` | `@ToolParam(required = false)` |

### AddDependencyAction

**AddDependencyAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddDependencyAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**AddDependencyAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddDependencyAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `blockerId` | `Long` | `@NotNull @Positive` |
| `blockedId` | `Long` | `@NotNull @Positive` |

### AddMemberAction

**AddMemberAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddMemberAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**AddMemberAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddMemberAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `userId` | `Long` | `@NotNull @Positive` |

### AddRetroCardAction

**AddRetroCardAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddRetroCardAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**AddRetroCardAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/AddRetroCardAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `retroId` | `Long` | `@NotNull @Positive` |
| `column` | `RetroColumn` | `@NotNull` |
| `body` | `String` | `@NotBlank` |

### ArchiveProjectAction

**ArchiveProjectAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ArchiveProjectAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ArchiveProjectAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ArchiveProjectAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `reason` | `String` | `@ToolParam(required = false)` |

### CancelSprintAction

**CancelSprintAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CancelSprintAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CancelSprintAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CancelSprintAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |
| `reason` | `String` | `@ToolParam(required = false) @Size(max = 1000)` |

### ChangeRolesAction

**ChangeRolesAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ChangeRolesAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ChangeRolesAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ChangeRolesAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `userId` | `Long` | `@NotNull @Positive` |
| `roles` | `Set<@NotNull ProjectRole>` | `@NotEmpty` |

### CloseRetroAction

**CloseRetroAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseRetroAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CloseRetroAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseRetroAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `retroId` | `Long` | `@NotNull @Positive` |

### CloseSprintAction

**CloseSprintAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseSprintAction.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CloseSprintAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CloseSprintAction.java#L25).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |
| `goalAchieved` | `SprintGoalAchieved` | `@ToolParam(required = false)` |
| `goalNote` | `String` | `@ToolParam(required = false)` |
| `carryOverSprintId` | `Long` | `@ToolParam(required = false)` |
| `toBacklog` | `Boolean` | `@ToolParam(required = false)` |

### CompleteProjectAction

**CompleteProjectAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CompleteProjectAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CompleteProjectAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CompleteProjectAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `openTasks` | `CompleteProjectRequest.OpenTasks` | `@ToolParam(required = false)` |
| `lessonsLearned` | `String` | `@ToolParam(required = false)` |

### CreateAllocationAction

**CreateAllocationAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateAllocationAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CreateAllocationAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateAllocationAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `userId` | `Long` | `@NotNull @Positive` |
| `taskId` | `Long` | `@ToolParam(required = false)` |
| `percent` | `Integer` | `@NotNull @Min(1) @Max(100)` |
| `startDate` | `LocalDate` | `@NotNull` |
| `endDate` | `LocalDate` | `@ToolParam(required = false)` |
| `note` | `String` | `@ToolParam(required = false)` |

### CreateMilestoneAction

**CreateMilestoneAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateMilestoneAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CreateMilestoneAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateMilestoneAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank` |
| `targetDate` | `LocalDate` | `@NotNull` |
| `description` | `String` | `@ToolParam(required = false)` |

### CreateRetroActionAction

**CreateRetroActionAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateRetroActionAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**CreateRetroActionAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/CreateRetroActionAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `retroId` | `Long` | `@NotNull @Positive` |
| `title` | `String` | `@NotBlank` |
| `ownerId` | `Long` | `@NotNull @Positive` |
| `itemId` | `Long` | `@ToolParam(required = false)` |
| `sprintId` | `Long` | `@ToolParam(required = false)` |

### DeleteColumnAction

**DeleteColumnAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteColumnAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**DeleteColumnAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteColumnAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `columnId` | `Long` | `@NotNull @Positive` |
| `targetColumnId` | `Long` | `@ToolParam(required = false)` |

### DeleteMilestoneAction

**DeleteMilestoneAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteMilestoneAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**DeleteMilestoneAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteMilestoneAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `milestoneId` | `Long` | `@NotNull @Positive` |

### DeleteTaskAction

**DeleteTaskAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTaskAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**DeleteTaskAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTaskAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |

### DeleteTimeAction

**DeleteTimeAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTimeAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**DeleteTimeAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/DeleteTimeAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `entryId` | `Long` | `@NotNull @Positive` |

### EditAllocationAction

**EditAllocationAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditAllocationAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**EditAllocationAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditAllocationAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `allocationId` | `Long` | `@NotNull @Positive` |
| `percent` | `Integer` | `@NotNull @Min(1) @Max(100)` |
| `startDate` | `LocalDate` | `@NotNull` |
| `endDate` | `LocalDate` | `@ToolParam(required = false)` |
| `note` | `String` | `@ToolParam(required = false)` |

### EditColumnAction

**EditColumnAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditColumnAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**EditColumnAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditColumnAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `columnId` | `Long` | `@NotNull @Positive` |
| `name` | `String` | `@ToolParam(required = false)` |
| `category` | `BoardColumnCategory` | `@ToolParam(required = false)` |
| `wipLimit` | `Integer` | `@ToolParam(required = false)` |
| `clearWipLimit` | `Boolean` | `@ToolParam(required = false)` |

### EditMilestoneAction

**EditMilestoneAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditMilestoneAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**EditMilestoneAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditMilestoneAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `milestoneId` | `Long` | `@NotNull @Positive` |
| `name` | `String` | `@NotBlank` |
| `targetDate` | `LocalDate` | `@NotNull` |
| `description` | `String` | `@ToolParam(required = false)` |

### EditSprintAction

**EditSprintAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditSprintAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**EditSprintAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditSprintAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |
| `name` | `String` | `@ToolParam(required = false)` |
| `goal` | `String` | `@ToolParam(required = false)` |
| `startDate` | `LocalDate` | `@ToolParam(required = false)` |
| `endDate` | `LocalDate` | `@ToolParam(required = false)` |
| `capacity` | `Integer` | `@ToolParam(required = false)` |
| `clearCapacity` | `Boolean` | `@ToolParam(required = false)` |

### EditTimeAction

**EditTimeAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditTimeAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**EditTimeAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/EditTimeAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `entryId` | `Long` | `@NotNull @Positive` |
| `workDate` | `LocalDate` | `@NotNull` |
| `minutes` | `Integer` | `@NotNull @Positive` |
| `note` | `String` | `@ToolParam(required = false)` |

### LinkMilestoneAction

**LinkMilestoneAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LinkMilestoneAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**LinkMilestoneAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LinkMilestoneAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `milestoneId` | `Long` | `@ToolParam(required = false)` |

### LogTimeAction

**LogTimeAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LogTimeAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**LogTimeAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/LogTimeAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `workDate` | `LocalDate` | `@NotNull` |
| `minutes` | `Integer` | `@NotNull @Positive` |
| `note` | `String` | `@ToolParam(required = false)` |

### ManagementBatchAction

**ManagementBatchAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ManagementBatchAction.java#L51).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ManagementBatchAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ManagementBatchAction.java#L52).

| Field | Type | Annotations |
| --- | --- | --- |
| `actionType` | `String` | `@ToolParam(description = "Action type of an available non-destructive management tool, e.g. LINK_MILESTONE_TASKS") @NotBlank` |
| `parameters` | `Map<String, Object>` | `@ToolParam(description = "One item using the exact fields of that tool\'s item schema") @NotEmpty` |

### MoveSprintTasksAction

**MoveSprintTasksAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/MoveSprintTasksAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**MoveSprintTasksAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/MoveSprintTasksAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `sprintId` | `Long` | `@ToolParam(required = false)` |
| `afterTaskId` | `Long` | `@ToolParam(required = false)` |

### OpenRetroAction

**OpenRetroAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/OpenRetroAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**OpenRetroAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/OpenRetroAction.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |
| `cards` | `List<@NotNull @Valid Card>` | `@ToolParam(required = false) @Size(max = 19)` |

**OpenRetroAction.Card** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/OpenRetroAction.java#L39).

| Field | Type | Annotations |
| --- | --- | --- |
| `column` | `RetroColumn` | `@NotNull` |
| `body` | `String` | `@NotBlank` |

### PlanSprintAction

**PlanSprintAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/PlanSprintAction.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**PlanSprintAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/PlanSprintAction.java#L25).

| Field | Type | Annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank` |
| `goal` | `String` | `@NotBlank` |
| `startDate` | `LocalDate` | `@ToolParam(required = false)` |
| `endDate` | `LocalDate` | `@ToolParam(required = false)` |
| `capacity` | `Integer` | `@ToolParam(required = false)` |
| `taskIds` | `List<@NotNull @Positive Long>` | `@ToolParam(required = false) @Size(max = 19)` |
| `highestPriorityCount` | `Integer` | `@ToolParam(required = false) @Min(1) @Max(19)` |

### RemoveDependencyAction

**RemoveDependencyAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveDependencyAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**RemoveDependencyAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveDependencyAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `blockerId` | `Long` | `@NotNull @Positive` |
| `blockedId` | `Long` | `@NotNull @Positive` |

### RemoveMemberAction

**RemoveMemberAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveMemberAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**RemoveMemberAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RemoveMemberAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `userId` | `Long` | `@NotNull @Positive` |

### ReopenProjectAction

**ReopenProjectAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReopenProjectAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ReopenProjectAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReopenProjectAction.java#L22).

No fields.

### ReorderBacklogAction

**ReorderBacklogAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderBacklogAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ReorderBacklogAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderBacklogAction.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |
| `position` | `Position` | `@NotNull` |
| `anchorTaskId` | `Long` | `@ToolParam(required = false)` |

### ReorderColumnsAction

**ReorderColumnsAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderColumnsAction.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**ReorderColumnsAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/ReorderColumnsAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `columnIds` | `List<@NotNull @Positive Long>` | `@NotEmpty @Size(max = 20)` |

### RestoreMilestoneAction

**RestoreMilestoneAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreMilestoneAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**RestoreMilestoneAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreMilestoneAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `milestoneId` | `Long` | `@NotNull @Positive` |

### RestoreTaskAction

**RestoreTaskAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreTaskAction.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**RestoreTaskAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/RestoreTaskAction.java#L19).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |

### StartSprintAction

**StartSprintAction.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/StartSprintAction.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `items` | `List<@NotNull @Valid Item>` | `@NotEmpty @Size(max = 20)` |

**StartSprintAction.Item** — [source](../../src/main/java/team/sprintory_backend/ai/agent/proposals/management/StartSprintAction.java#L22).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |
| `startDate` | `LocalDate` | `@ToolParam(required = false)` |
| `endDate` | `LocalDate` | `@ToolParam(required = false)` |
| `goal` | `String` | `@ToolParam(required = false)` |

### FindDeletedMilestonesTool

**FindDeletedMilestonesTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedMilestonesTool.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `query` | `String` | `@NotBlank @Size(max = 255)` |

**FindDeletedMilestonesTool.Row** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedMilestonesTool.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `name` | `String` | — |

### FindDeletedTasksTool

**FindDeletedTasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedTasksTool.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `query` | `String` | `@NotBlank @Size(max = 255)` |

**FindDeletedTasksTool.Row** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindDeletedTasksTool.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |

### FindMemberTool

**FindMemberTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindMemberTool.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `name` | `String` | `@ToolParam(description = "A first name or a last name, or part of one; not both together") @NotBlank @Size(max = 100)` |

### FindWorkspaceMembersTool

**FindWorkspaceMembersTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindWorkspaceMembersTool.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `name` | `String` | `@NotBlank @Size(max = 100)` |

**FindWorkspaceMembersTool.Person** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/FindWorkspaceMembersTool.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |

### GetBurndownTool

**GetBurndownTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetBurndownTool.java#L25).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "The sprint id, from list_sprints; omit it for the active sprint") @Positive` |

### GetProgressReportTool

**GetProgressReportTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetProgressReportTool.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `from` | `LocalDate` | `@ToolParam(required = false, description = "Trend start (YYYY-MM-DD); give both from and to, or neither for the default range")` |
| `to` | `LocalDate` | `@ToolParam(required = false, description = "Trend end (YYYY-MM-DD)")` |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "Only tasks of this sprint id") @Positive` |
| `milestoneId` | `Long` | `@ToolParam(required = false, description = "Only tasks of this milestone id") @Positive` |

### GetRetrospectiveTool

**GetRetrospectiveTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetRetrospectiveTool.java#L20).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@NotNull @Positive` |

**GetRetrospectiveTool.Card** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetRetrospectiveTool.java#L21).

| Field | Type | Annotations |
| --- | --- | --- |
| `itemId` | `Long` | — |
| `column` | `String` | — |
| `body` | `String` | — |

### GetScheduleConflictsTool

**GetScheduleConflictsTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetScheduleConflictsTool.java#L28).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "Only conflicts touching tasks of this sprint id") @Positive` |
| `milestoneId` | `Long` | `@ToolParam(required = false, description = "Only conflicts touching tasks of this milestone id") @Positive` |

### GetSprintTool

**GetSprintTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetSprintTool.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `sprintId` | `Long` | `@ToolParam(description = "The sprint id, from list_sprints") @NotNull @Positive` |

### GetSuggestedPrioritiesTool

**GetSuggestedPrioritiesTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetSuggestedPrioritiesTool.java#L24).

| Field | Type | Annotations |
| --- | --- | --- |
| `mismatchesOnly` | `Boolean` | `@ToolParam(required = false, description = "true for only the tasks whose priority should be raised; omit for every open task")` |
| `page` | `Integer` | `@ToolParam(required = false, description = "Page number from 0; each page has up to 50 tasks") @PositiveOrZero` |

### GetTaskDependenciesTool

**GetTaskDependenciesTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTaskDependenciesTool.java#L29).

| Field | Type | Annotations |
| --- | --- | --- |
| `task` | `String` | `@ToolParam(description = "A task key like MOB-42, or a task id") @NotBlank @Size(max = 30)` |

### GetTaskTool

**GetTaskTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTaskTool.java#L40).

| Field | Type | Annotations |
| --- | --- | --- |
| `task` | `String` | `@ToolParam(description = "A task key like MOB-42, or a task id") @NotBlank @Size(max = 30)` |

### GetTimeReportTool

**GetTimeReportTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetTimeReportTool.java#L25).

| Field | Type | Annotations |
| --- | --- | --- |
| `from` | `LocalDate` | `@ToolParam(required = false, description = "First day (YYYY-MM-DD); default 13 days before to")` |
| `to` | `LocalDate` | `@ToolParam(required = false, description = "Last day (YYYY-MM-DD); default today")` |
| `userId` | `Long` | `@ToolParam(required = false, description = "Only time logged by this user id, from find_member") @Positive` |
| `taskId` | `Long` | `@ToolParam(required = false, description = "Only time on this task id") @Positive` |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "Only tasks of this sprint id") @Positive` |

### GetVelocityTool

**GetVelocityTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetVelocityTool.java#L26).

| Field | Type | Annotations |
| --- | --- | --- |
| `limit` | `Integer` | `@ToolParam(required = false, description = "How many recent completed sprints, 1 to 20; default 6") @Min(1) @Max(20)` |

### GetWorkloadTool

**GetWorkloadTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/GetWorkloadTool.java#L23).

| Field | Type | Annotations |
| --- | --- | --- |
| `from` | `LocalDate` | `@ToolParam(required = false, description = "First day (YYYY-MM-DD); give both from and to, or neither for the next 8 weeks")` |
| `to` | `LocalDate` | `@ToolParam(required = false, description = "Last day (YYYY-MM-DD)")` |

### ListInsightsTool

**ListInsightsTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListInsightsTool.java#L26).

| Field | Type | Annotations |
| --- | --- | --- |
| `type` | `InsightType` | `@ToolParam(required = false, description = "Only insights of this type; omit for all")` |

### ListOwnTimeEntriesTool

**ListOwnTimeEntriesTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListOwnTimeEntriesTool.java#L18).

| Field | Type | Annotations |
| --- | --- | --- |
| `taskId` | `Long` | `@NotNull @Positive` |

### ListTasksTool

**ListTasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/ListTasksTool.java#L29).

| Field | Type | Annotations |
| --- | --- | --- |
| `q` | `String` | `@ToolParam(required = false, description = "Words from the title, or a task key") @Size(max = 255)` |
| `type` | `String` | `@ToolParam(required = false, description = "STORY, TASK or BUG")` |
| `priority` | `String` | `@ToolParam(required = false, description = "HIGHEST, HIGH, MEDIUM, LOW or LOWEST")` |
| `statusId` | `Long` | `@ToolParam(required = false, description = "A board column id, from get_board")` |
| `assigneeIds` | `List<Long>` | `@ToolParam(required = false, description = "User ids of assignees, from find_member; any of them matches") @Size(max = 20)` |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "A sprint id, from list_sprints")` |
| `noSprint` | `Boolean` | `@ToolParam(required = false, description = "true for tasks in no sprint (the Scrum backlog)")` |
| `milestoneId` | `Long` | `@ToolParam(required = false, description = "A milestone id, from list_milestones")` |
| `blockedOnly` | `Boolean` | `@ToolParam(required = false, description = "true for tasks with an open blocker")` |
| `overdueOnly` | `Boolean` | `@ToolParam(required = false, description = "true for tasks past their due date and not done")` |
| `page` | `Integer` | `@ToolParam(required = false, description = "Page number from 0; each page has up to 50 tasks") @PositiveOrZero` |

### SearchTasksTool

**SearchTasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/read/SearchTasksTool.java#L27).

| Field | Type | Annotations |
| --- | --- | --- |
| `query` | `String` | `@ToolParam(description = "Words from the task title, or a task key like MOB-42") @NotBlank @Size(max = 255)` |

### AddCommentTool

**AddCommentTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/AddCommentTool.java#L25).

| Field | Type | Annotations |
| --- | --- | --- |
| `task` | `String` | `@ToolParam(description = "A task or subtask key like MOB-42, or its id") @NotBlank @Size(max = 30)` |
| `body` | `String` | `@ToolParam(description = "Plain text, no Markdown. @[7] mentions and notifies the person with user id 7, from find_member") @NotBlank` |

### CreateSubtasksTool

**CreateSubtasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateSubtasksTool.java#L27).

| Field | Type | Annotations |
| --- | --- | --- |
| `parent` | `String` | `@ToolParam(description = "The parent task\'s key like MOB-42, or its id; a subtask cannot be a parent") @NotBlank @Size(max = 30)` |
| `subtasks` | `List<@NotNull NewSubtask>` | `@ToolParam(description = "1 to 20 new subtasks") @NotEmpty` |

**CreateSubtasksTool.NewSubtask** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateSubtasksTool.java#L33).

| Field | Type | Annotations |
| --- | --- | --- |
| `title` | `String` | — |
| `description` | `String` | `@ToolParam(required = false, description = "Plain text, no Markdown. @[7] mentions the person with user id 7")` |
| `assigneeIds` | `List<Long>` | `@ToolParam(required = false, description = "User ids, from find_member")` |
| `statusId` | `Long` | `@ToolParam(required = false, description = "A board column, from get_board; the first one if left out")` |
| `estimateMinutes` | `Integer` | `@ToolParam(required = false, description = "Time estimate in minutes")` |
| `labels` | `List<String>` | `@ToolParam(required = false)` |

### CreateTasksTool

**CreateTasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateTasksTool.java#L26).

| Field | Type | Annotations |
| --- | --- | --- |
| `tasks` | `List<@NotNull NewTask>` | `@ToolParam(description = "1 to 20 new tasks") @NotEmpty` |

**CreateTasksTool.NewTask** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/CreateTasksTool.java#L30).

| Field | Type | Annotations |
| --- | --- | --- |
| `title` | `String` | — |
| `type` | `TaskType` | `@ToolParam(required = false)` |
| `priority` | `TaskPriority` | `@ToolParam(required = false)` |
| `description` | `String` | `@ToolParam(required = false, description = "Plain text, no Markdown. @[7] mentions the person with user id 7")` |
| `assigneeIds` | `List<Long>` | `@ToolParam(required = false, description = "User ids, from find_member")` |
| `estimate` | `Integer` | `@ToolParam(required = false, description = "Story points")` |
| `labels` | `List<String>` | `@ToolParam(required = false)` |
| `startDate` | `LocalDate` | `@ToolParam(required = false, description = "Set startDate and dueDate together")` |
| `dueDate` | `LocalDate` | `@ToolParam(required = false)` |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "From list_sprints; only a Scrum Master can plan a sprint")` |
| `milestoneId` | `Long` | `@ToolParam(required = false, description = "From list_milestones")` |

### UpdateTasksTool

**UpdateTasksTool.Input** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/UpdateTasksTool.java#L32).

| Field | Type | Annotations |
| --- | --- | --- |
| `tasks` | `List<@NotNull @Valid Edit>` | `@ToolParam(description = "1 to 20 tasks to change, each listed once") @NotEmpty` |

**UpdateTasksTool.Edit** — [source](../../src/main/java/team/sprintory_backend/ai/agent/tools/write/UpdateTasksTool.java#L36).

| Field | Type | Annotations |
| --- | --- | --- |
| `task` | `String` | `@ToolParam(description = "A task or subtask key like MOB-42, or its id") @NotBlank @Size(max = 30)` |
| `title` | `String` | `@ToolParam(required = false)` |
| `type` | `TaskType` | `@ToolParam(required = false)` |
| `priority` | `TaskPriority` | `@ToolParam(required = false)` |
| `statusId` | `Long` | `@ToolParam(required = false, description = "The board column to move to, from get_board")` |
| `description` | `String` | `@ToolParam(required = false, description = "The complete new text, plain, no Markdown. @[7] mentions the person with user id 7")` |
| `assigneeIds` | `List<Long>` | `@ToolParam(required = false, description = "The complete new list of user ids, from find_member; it replaces the current one, [] unassigns everyone")` |
| `estimate` | `Integer` | `@ToolParam(required = false, description = "Story points; not for subtasks")` |
| `estimateMinutes` | `Integer` | `@ToolParam(required = false, description = "Time estimate in minutes; only for subtasks")` |
| `labels` | `List<String>` | `@ToolParam(required = false, description = "The complete new list")` |
| `startDate` | `LocalDate` | `@ToolParam(required = false, description = "Set startDate and dueDate together")` |
| `dueDate` | `LocalDate` | `@ToolParam(required = false)` |
| `sprintId` | `Long` | `@ToolParam(required = false, description = "From list_sprints; only a Scrum Master can plan a sprint")` |
| `milestoneId` | `Long` | `@ToolParam(required = false, description = "From list_milestones")` |
| `clear` | `Set<UpdateTasksAction.Clear>` | `@ToolParam(required = false, description = "Fields to empty; SPRINT moves the task to the backlog")` |
