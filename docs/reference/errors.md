# Error reference

Every error has the same JSON shape, described in [API conventions](../api-conventions.md#4-standard-error-responses). Clients should decide by the `code` and show the `message` to the person. This page lists all 60 codes with their HTTP status and meaning.

Errors in the [project chat](../project-chat-docs.md) use the same codes, but arrive over the WebSocket.

## General

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `VALIDATION_ERROR` | 400 | One or more fields are missing or not valid. `fieldErrors` names each field. | [ExceptionHandler.handleValidation](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L360) |
| `BAD_REQUEST` | 400 | The request is not valid, for example unreadable JSON or a wrong parameter. Requests that Spring refuses itself, such as a wrong HTTP method (405), also use this code with their own status. | [ExceptionHandler.handleBadRequest](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L210), [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L400) |
| `ACCESS_DENIED` | 403 | The person can see this, but their role does not allow the action. | [ExceptionHandler.handleAccessDenied](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L125) |
| `RESOURCE_NOT_FOUND` | 404 | It does not exist, or the person is not allowed to know that it exists. | [ExceptionHandler.handleNotFound](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L132) |
| `CONFLICT` | 409 | The action does not fit the current state, for example a change in a completed project or in an ended sprint. The message gives the reason. | [ExceptionHandler.handleSprintConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L155), [ExceptionHandler.handleProjectLifecycleConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L163) |
| `INTERNAL_ERROR` | 500 | An unexpected problem on the server. The details are only in the server log. | [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L400) |
| `NOT_IMPLEMENTED` | 501 | The server does not support this request. No feature uses it today. | [ExceptionHandler.handleUnexpected](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L400) |
| `SERVICE_UNAVAILABLE` | 503 | Something the request needs is not available now: an email could not be sent, the export service is busy or took too long, or Slack is not configured. | [ExceptionHandler.handleEmailDelivery](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L323), [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L377), [SlackException.unavailable](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L23) |

## Sign-in and accounts

See [authentication](../auth-endpoints.md).

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `AUTHENTICATION_ERROR` | 401 | Not signed in, or the email or password is wrong. | [ExceptionHandler.handleBadCredentials](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L78), [AppAuthenticationEntryPoint.commence](../../src/main/java/team/sprintory_backend/security/handlers/AppAuthenticationEntryPoint.java#L23) |
| `ACCOUNT_NOT_ACTIVATED` | 403 | The password is right, but the email address is not verified yet. | [ExceptionHandler.handleDisabled](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L119) |
| `INVALID_TOKEN` | 401 or 400 | A refresh token or an emailed link is missing, used or expired (401). When connecting GitHub or Slack, the connection attempt has expired (400). | [ExceptionHandler.handleInvalidToken](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L304), [GitHubIntegrationException.connectTokenExpired](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L34), [SlackException.invalidState](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L27) |
| `PROVIDER_MISMATCH` | 409 | The account uses Google sign-in, so it has no password. | [ExceptionHandler.handleProviderMismatch](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L310) |

## Workspaces and projects

See [workspaces](../workspaces-docs.md), [projects](../projects-docs.md) and [roles](../roles-docs.md).

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `WORKSPACE_ARCHIVED` | 409 | The workspace is archived, so nothing in it can change. | [ExceptionHandler.handleWorkspaceArchived](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L231) |
| `WORKSPACE_NOT_ARCHIVED` | 409 | The action needs an archived workspace. Archive it first. | [ExceptionHandler.handleWorkspaceNotArchived](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L237) |
| `LAST_WORKSPACE_ADMIN` | 409 | The workspace would be left without an admin. | [ExceptionHandler.handleLastWorkspaceAdmin](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L243) |
| `LAST_PROJECT_MANAGER` | 409 | The project would be left without a Project Manager. | [ExceptionHandler.handleLastProjectManager](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L249) |
| `INVALID_PROJECT_ROLES` | 400 | The chosen roles are not allowed, for example a role that the project's template does not offer. | [ExceptionHandler.handleInvalidProjectRoles](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L255) |
| `PROJECT_KEY_TAKEN` | 409 | Another project in the workspace already uses this key. | [ExceptionHandler.handleProjectKeyTaken](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L261) |
| `CHARTER_READ_ONLY` | 409 | The [project charter](../project-charter-docs.md) cannot be edited. In practice a closed project already answers `CONFLICT`. | [ExceptionHandler.handleCharterReadOnly](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L224) |

## Confirmations

These four codes are questions, not failures. Show the message, and if the person agrees, send the same request again with the field set to `true`.

| Code | Status | Meaning | Field | Source |
| --- | --- | --- | --- | --- |
| `BLOCKED_TASK_CONFIRMATION_REQUIRED` | 409 | The task moves forward while another open task blocks it. | `confirmBlocked` | [BlockedStateService.requireMoveConfirmation](../../src/main/java/team/sprintory_backend/dependency/services/BlockedStateService.java#L36) |
| `OPEN_SUBTASKS_CONFIRMATION_REQUIRED` | 409 | The task moves to a Done column while it still has open subtasks. | `confirmOpenSubtasks` | [ExceptionHandler.handleOpenSubtasks](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L215) |
| `SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED` | 409 | The new dates create a [schedule conflict](../schedule-docs.md). | `confirmScheduleConflict` | [ExceptionHandler.handleScheduleConflict](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L66) |
| `EARLY_CLOSE_CONFIRMATION_REQUIRED` | 409 | The sprint is closed before its end date. | `confirmEarlyClose` | [ExceptionHandler.handleEarlyClose](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L146) |

## Planning and work

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `SPRINT_ALREADY_ACTIVE` | 409 | The project already has an active [sprint](../sprints-docs.md). | [ExceptionHandler.handleSprintAlreadyActive](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L139) |
| `DEPENDENCY_ALREADY_EXISTS` | 409 | The two tasks are already linked this way. | [DependencyService.add](../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L68) |
| `DEPENDENCY_CYCLE` | 409 | The link would make a task wait for itself, directly or through other tasks. | [DependencyService.add](../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java#L68) |
| `MILESTONE_NAME_TAKEN` | 409 | The project already has a [milestone](../milestones-docs.md) with this name. | [MilestoneConflictException.nameTaken](../../src/main/java/team/sprintory_backend/milestone/exceptions/MilestoneConflictException.java#L22) |
| `MILESTONE_LIMIT_REACHED` | 409 | The project already has 50 milestones. | [MilestoneConflictException.limitReached](../../src/main/java/team/sprintory_backend/milestone/exceptions/MilestoneConflictException.java#L27) |
| `ALLOCATION_OVERLAP` | 409 | The person already has an [allocation](../allocations-docs.md) for the same work in these dates. | [AllocationConflictException.overlap](../../src/main/java/team/sprintory_backend/allocation/exceptions/AllocationConflictException.java#L27) |
| `INVALID_TIME_ENTRY` | 400 | The [time entry](../time-logging-docs.md) is not valid. The message gives the reason. | [TimeEntryException.getCode](../../src/main/java/team/sprintory_backend/timelog/exceptions/TimeEntryException.java#L9) |
| `TIME_DAILY_LIMIT_EXCEEDED` | 409 | The person would have more than 24 hours on one day in this workspace. | [TimeEntryConflictException.dailyLimitExceeded](../../src/main/java/team/sprintory_backend/timelog/exceptions/TimeEntryConflictException.java#L16) |
| `RETRO_SPRINT_NOT_ENDED` | 409 | A [retrospective](../retrospectives-docs.md) needs a completed or cancelled sprint. | [RetroConflictException.sprintNotEnded](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L22) |
| `RETRO_CLOSED` | 409 | The retrospective is closed and cannot change. | [RetroConflictException.closed](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L27) |
| `ALREADY_VOTED` | 409 | The person already voted for this card. | [RetroConflictException.alreadyVoted](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L31) |
| `NO_VOTES_LEFT` | 409 | The person already used their 3 votes in this retrospective. | [RetroConflictException.noVotesLeft](../../src/main/java/team/sprintory_backend/retro/exceptions/RetroConflictException.java#L35) |

## Text, files and exports

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `INVALID_RICH_TEXT` | 400 | The formatted text contains something that is not allowed. See the [text format](../mentions-docs.md). | [ExceptionHandler.handleInvalidRichText](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L268) |
| `INVALID_MENTION` | 400 | The text mentions a person or team that cannot be mentioned in this project. | [ExceptionHandler.handleInvalidMention](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L275) |
| `FILE_TOO_LARGE` | 413 | The file is over the size limit: 20 MB for [attachments](../attachments-docs.md). | [ExceptionHandler.handleFileTooLarge](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L285) |
| `TOO_MANY_FILES` | 400 | One upload can have at most 5 files. | [ExceptionHandler.handleTooManyFiles](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L292) |
| `FILE_TYPE_NOT_ALLOWED` | 415 | This type of file is not allowed, or the content does not match the file extension. | [ExceptionHandler.handleFileTypeNotAllowed](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L298) |
| `EXPORT_TOO_LARGE` | 413 | The [export](../report-exports-docs.md) has too much data. Choose a shorter period or more filters. | [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L377) |
| `EXPORT_RATE_LIMIT` | 429 | Too many exports in a short time. Try again in a minute. | [ExceptionHandler.handleExport](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L377) |

## GitHub, calendar and Slack

See [GitHub and calendar](../integrations-docs.md) and [Slack](../slack-docs.md).

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `GITHUB_AUTHORIZATION_FAILED` | 400 | GitHub did not accept the authorization. Connect again. | [GitHubIntegrationException.authorizationFailed](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L29) |
| `GITHUB_REPOSITORY_LIMIT_REACHED` | 409 | The project already has 5 connected repositories. | [GitHubIntegrationException.limitReached](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L44) |
| `GITHUB_REPOSITORY_ALREADY_CONNECTED` | 409 | The repository is already connected to this project. | [GitHubIntegrationException.alreadyConnected](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L49) |
| `GITHUB_UNAVAILABLE` | 502 | GitHub could not be reached. Try again later. | [GitHubIntegrationException.unavailable](../../src/main/java/team/sprintory_backend/github/exceptions/GitHubIntegrationException.java#L54) |
| `INVALID_WEBHOOK_SIGNATURE` | 401 | A message to the GitHub webhook was not signed with the right secret. Only GitHub calls this endpoint. | [ExceptionHandler.handleInvalidWebhookSignature](../../src/main/java/team/sprintory_backend/exceptionHandler/ExceptionHandler.java#L86) |
| `CALENDAR_FEED_RATE_LIMIT` | 429 | A calendar feed was downloaded too often in a short time. | [CalendarFeedException.rateLimited](../../src/main/java/team/sprintory_backend/calendar/exceptions/CalendarFeedException.java#L28) |
| `SLACK_AUTHORIZATION_FAILED` | 400 | Slack did not accept the authorization. Connect again. | [SlackException.authorization](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L31) |
| `SLACK_CHANNEL_LIMIT_REACHED` | 409 | The project already has 5 connected Slack channels. | [SlackException.limit](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L47) |
| `SLACK_NEEDS_RECONNECTING` | 409 | The connection to this channel no longer works. Connect the channel again. | [SlackException.broken](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L39) |
| `SLACK_FILE_SYNC_UNAVAILABLE` | 409 | This connection cannot share files yet. Connect the channel again, then turn on file sharing. | [SlackException.fileUnavailable](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L51) |
| `SLACK_RATE_LIMIT` | 429 | Too many Slack requests in a short time. Try again later. | [SlackException.rate](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L43) |
| `SLACK_UNAVAILABLE` | 502 | Slack could not be reached. Try again later. | [SlackException.upstream](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L35) |
| `SLACK_DELIVERY_FAILED` | 502 | Slack did not accept the message. | [SlackException.delivery](../../src/main/java/team/sprintory_backend/slack/exceptions/SlackException.java#L55) |

## Assistant

See [assistant](../ai-docs.md).

| Code | Status | Meaning | Source |
| --- | --- | --- | --- |
| `AI_DISABLED` | 409 | A workspace admin turned the assistant off. | [AiException.disabled](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L42) |
| `AI_UNAVAILABLE` | 503 | The AI service is not configured or does not answer. | [AiException.unavailable](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L38) |
| `AI_BUDGET_EXCEEDED` | 429 | The monthly limit for AI use is reached. | [AiException.budgetExceeded](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L50) |
| `AI_RATE_LIMIT` | 429 | The person asked more than 30 questions in one hour. | [AiException.rateLimited](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L46) |
| `AI_SUMMARY_COOLDOWN` | 429 | The person generated this kind of summary a short time ago. The `Retry-After` header says how long to wait. | [AiException.summaryCooldown](../../src/main/java/team/sprintory_backend/ai/agent/exceptions/AiException.java#L31) |
