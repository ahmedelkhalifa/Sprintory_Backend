# Error reference

The common error envelope is described in [API conventions](../api-conventions.md). Codes below are the actual enum entries; status depends on the exception handler or calling feature (including STOMP). This table links to code paths that explicitly reference each code, not a promise that every code is reachable.

| Code | Direct references (source) |
| --- | --- |
| `VALIDATION_ERROR` | [ExceptionHandler.handleValidation](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L359) |
| `INVALID_TIME_ENTRY` | [TimeEntryException.getCode](../../src/main/java/team/sprintory_backend/timelog/exceptions/TimeEntryException.java#L9) |
| `TIME_DAILY_LIMIT_EXCEEDED` | [TimeEntryConflictException.dailyLimitExceeded](../../src/main/java/team/sprintory_backend/timelog/exceptions/TimeEntryConflictException.java#L16) |
| `BAD_REQUEST` | [ExceptionHandler.handleBadRequest](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L209), [ExceptionHandler.handleUnreadableBody](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L334), [ExceptionHandler.handleTypeMismatch](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L344), [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L388), [GitHubIntegrationException.repositoryNotAvailable](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L39) (+1 additional references) |
| `AUTHENTICATION_ERROR` | [ExceptionHandler.handleBadCredentials](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L77), [AuthController.me](../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L87), [AppAccessDeniedHandler.handle](../../src/main/java/team/sprintory_backend/security/handlers/AppAccessDeniedHandler.java#L26), [AppAuthenticationEntryPoint.commence](../../src/main/java/team/sprintory_backend/security/handlers/AppAuthenticationEntryPoint.java#L23) |
| `ACCESS_DENIED` | [ExceptionHandler.handleAccessDenied](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L124), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87), [AppAccessDeniedHandler.handle](../../src/main/java/team/sprintory_backend/security/handlers/AppAccessDeniedHandler.java#L26) |
| `ACCOUNT_NOT_ACTIVATED` | [ExceptionHandler.handleDisabled](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L118) |
| `RESOURCE_NOT_FOUND` | [ExceptionHandler.handleNotFound](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L131), [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L388), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87) |
| `CONFLICT` | [AiException.busy](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L27), [AllocationConflictException.readOnlyProject](../../src/main/java/team/sprintory_backend/allocation/exceptions/AllocationConflictException.java#L35), [ExceptionHandler.handleSprintConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L154), [ExceptionHandler.handleProjectLifecycleConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L162), [ExceptionHandler.handleTaskDatesReadOnly](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L168) (+8 additional references) |
| `DEPENDENCY_ALREADY_EXISTS` | [DependencyService.add](../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L68) |
| `DEPENDENCY_CYCLE` | [DependencyService.add](../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L68) |
| `BLOCKED_TASK_CONFIRMATION_REQUIRED` | [ConfirmationType.requiredBy](../../src/main/java/team/sprintory_backend/ai/agent/proposals/ConfirmationType.java#L27), [BlockedStateService.requireMoveConfirmation](../../src/main/java/team/sprintory_backend/dependency/services/BlockedStateService.java#L36) |
| `SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED` | [ExceptionHandler.handleScheduleConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L65) |
| `SPRINT_ALREADY_ACTIVE` | [ExceptionHandler.handleSprintAlreadyActive](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L138) |
| `EARLY_CLOSE_CONFIRMATION_REQUIRED` | [ExceptionHandler.handleEarlyClose](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L145) |
| `OPEN_SUBTASKS_CONFIRMATION_REQUIRED` | [ExceptionHandler.handleOpenSubtasks](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L214) |
| `RETRO_SPRINT_NOT_ENDED` | [RetroConflictException.sprintNotEnded](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L22) |
| `RETRO_CLOSED` | [RetroConflictException.closed](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L27) |
| `ALREADY_VOTED` | [RetroConflictException.alreadyVoted](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L31) |
| `NO_VOTES_LEFT` | [RetroConflictException.noVotesLeft](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L35) |
| `MILESTONE_NAME_TAKEN` | [MilestoneConflictException.nameTaken](../../src/main/java/team/sprintory_backend/milestone/exceptions/MilestoneConflictException.java#L22) |
| `MILESTONE_LIMIT_REACHED` | [MilestoneConflictException.limitReached](../../src/main/java/team/sprintory_backend/milestone/exceptions/MilestoneConflictException.java#L27) |
| `ALLOCATION_OVERLAP` | [AllocationConflictException.overlap](../../src/main/java/team/sprintory_backend/allocation/exceptions/AllocationConflictException.java#L27) |
| `SLACK_AUTHORIZATION_FAILED` | [SlackException.authorization](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L31) |
| `SLACK_CHANNEL_LIMIT_REACHED` | [SlackException.limit](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L47) |
| `SLACK_NEEDS_RECONNECTING` | [SlackException.broken](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L39) |
| `SLACK_RATE_LIMIT` | [SlackException.rate](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L43) |
| `SLACK_UNAVAILABLE` | [SlackException.upstream](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L35) |
| `SLACK_DELIVERY_FAILED` | [SlackException.delivery](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L55) |
| `SLACK_FILE_SYNC_UNAVAILABLE` | [SlackException.fileUnavailable](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L51) |
| `GITHUB_AUTHORIZATION_FAILED` | [GitHubIntegrationException.authorizationFailed](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L29) |
| `GITHUB_UNAVAILABLE` | [GitHubIntegrationException.unavailable](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L54) |
| `GITHUB_REPOSITORY_LIMIT_REACHED` | [GitHubIntegrationException.limitReached](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L44) |
| `GITHUB_REPOSITORY_ALREADY_CONNECTED` | [GitHubIntegrationException.alreadyConnected](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L49) |
| `INVALID_WEBHOOK_SIGNATURE` | [ExceptionHandler.handleInvalidWebhookSignature](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L85) |
| `CALENDAR_FEED_RATE_LIMIT` | [CalendarFeedException.rateLimited](../../src/main/java/team/sprintory_backend/calendar/exceptions/CalendarFeedException.java#L28) |
| `AI_UNAVAILABLE` | [AiException.unavailable](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L38) |
| `AI_DISABLED` | [AiException.disabled](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L42) |
| `AI_RATE_LIMIT` | [AiException.rateLimited](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L46) |
| `AI_BUDGET_EXCEEDED` | [AiException.budgetExceeded](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L50) |
| `AI_SUMMARY_COOLDOWN` | [AiException.summaryCooldown](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L31) |
| `PROVIDER_MISMATCH` | [ExceptionHandler.handleProviderMismatch](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L309) |
| `INVALID_TOKEN` | [ExceptionHandler.handleInvalidToken](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L303), [GitHubIntegrationException.connectTokenExpired](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L34), [SlackException.invalidState](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L27) |
| `WORKSPACE_ARCHIVED` | [ExceptionHandler.handleWorkspaceArchived](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L230), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87) |
| `CHARTER_READ_ONLY` | [ExceptionHandler.handleCharterReadOnly](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L223) |
| `WORKSPACE_NOT_ARCHIVED` | [ExceptionHandler.handleWorkspaceNotArchived](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L236) |
| `LAST_WORKSPACE_ADMIN` | [ExceptionHandler.handleLastWorkspaceAdmin](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L242) |
| `LAST_PROJECT_MANAGER` | [ExceptionHandler.handleLastProjectManager](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L248) |
| `INVALID_PROJECT_ROLES` | [ExceptionHandler.handleInvalidProjectRoles](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L254) |
| `PROJECT_KEY_TAKEN` | [ExceptionHandler.handleProjectKeyTaken](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L260) |
| `INVALID_RICH_TEXT` | [ExceptionHandler.handleInvalidRichText](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L267), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87) |
| `INVALID_MENTION` | [ExceptionHandler.handleInvalidMention](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L274), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87) |
| `FILE_TOO_LARGE` | [ExceptionHandler.handleFileTooLarge](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L284) |
| `EXPORT_TOO_LARGE` | [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L376) |
| `EXPORT_RATE_LIMIT` | [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L376) |
| `TOO_MANY_FILES` | [ExceptionHandler.handleTooManyFiles](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L291) |
| `FILE_TYPE_NOT_ALLOWED` | [ExceptionHandler.handleFileTypeNotAllowed](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L297) |
| `INTERNAL_ERROR` | [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L376), [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L388), [ChatStompController.error](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java#L87) |
| `NOT_IMPLEMENTED` | [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L388) |
| `SERVICE_UNAVAILABLE` | [ExceptionHandler.handleEmailDelivery](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L322), [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L376), [SlackException.unavailable](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L23) |
