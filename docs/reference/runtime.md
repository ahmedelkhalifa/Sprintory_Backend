# Scheduled jobs and event listeners

This page lists everything the backend does without a request: scheduled jobs, and code that reacts to an event.

- A **cron** time has the fields second, minute, hour, day, month and weekday. `0 10 4 * * *` means every day at 04:10. Without a `zone`, the server's own time zone is used.
- **fixedDelay** and **fixedRate** are in milliseconds. `15000` means every 15 seconds.
- A listener with `AFTER_COMMIT` runs only after the change has been saved. The other listeners run together with the change, so they are undone if it fails. One runs only once, when the backend has started (`ApplicationReadyEvent`).

## Scheduled methods

| Handler | Schedule |
| --- | --- |
| [ProposalService.expireOld](../../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java#L159) | `@Scheduled(cron = "0 0 4 * * *")` |
| [ConversationService.cleanup](../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java#L176) | `@Scheduled(cron = "0 20 4 * * *")` |
| [AttachmentCleanupJob.run](../../src/main/java/team/sprintory_backend/attachment/services/AttachmentCleanupJob.java#L57) | `@Scheduled(cron = "0 10 4 * * *")` |
| [GitHubDeliveryWorker.processPending](../../src/main/java/team/sprintory_backend/github/services/GitHubDeliveryWorker.java#L23) | `@Scheduled(fixedDelay = 5000, initialDelay = 10000)` |
| [GitHubWebhookService.deleteOld](../../src/main/java/team/sprintory_backend/github/services/GitHubWebhookService.java#L93) | `@Scheduled(cron = "0 20 4 * * *")` |
| [EmailOutboxService.deleteFinished](../../src/main/java/team/sprintory_backend/notification/services/EmailOutboxService.java#L77) | `@Scheduled(cron = "0 55 3 * * *")` |
| [EmailOutboxWorker.sendDue](../../src/main/java/team/sprintory_backend/notification/services/EmailOutboxWorker.java#L24) | `@Scheduled(fixedDelay = 15000, initialDelay = 15000)` |
| [NotificationService.deleteExpired](../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java#L178) | `@Scheduled(cron = "0 50 3 * * *")` |
| [NotificationStreamService.keepAlive](../../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java#L119) | `@Scheduled(fixedRate = 25000)` |
| [HandoverWorker.dispatch](../../src/main/java/team/sprintory_backend/project/handover/HandoverWorker.java#L35) | `@Scheduled(fixedDelay = 5000, initialDelay = 5000)` |
| [HandoverWorker.prune](../../src/main/java/team/sprintory_backend/project/handover/HandoverWorker.java#L53) | `@Scheduled(cron = "0 5 4 * * *")` |
| [LoginFailureTracker.pruneStale](../../src/main/java/team/sprintory_backend/security/auth/services/LoginFailureTracker.java#L87) | `@Scheduled(fixedRate = 15 * 60 * 1000)` |
| [OneTimeTokenService.deleteExpired](../../src/main/java/team/sprintory_backend/security/auth/services/OneTimeTokenService.java#L80) | `@Scheduled(cron = "0 20 3 * * *")` |
| [RefreshTokenService.deleteExpired](../../src/main/java/team/sprintory_backend/security/auth/services/RefreshTokenService.java#L100) | `@Scheduled(cron = "0 15 3 * * *")` |
| [SlackFileWorker.poll](../../src/main/java/team/sprintory_backend/slack/services/SlackFileWorker.java#L36) | `@Scheduled(fixedDelay = 1000, initialDelay = 10000)` |
| [SlackFileWorker.cleanup](../../src/main/java/team/sprintory_backend/slack/services/SlackFileWorker.java#L69) | `@Scheduled(fixedDelay = 60000, initialDelay = 15000)` |
| [SlackWorker.sendDue](../../src/main/java/team/sprintory_backend/slack/services/SlackWorker.java#L35) | `@Scheduled(fixedDelay = 1000, initialDelay = 10000)` |
| [SlackWorker.cleanup](../../src/main/java/team/sprintory_backend/slack/services/SlackWorker.java#L72) | `@Scheduled(fixedDelay = 60000, initialDelay = 15000)` |
| [SprintReminderJob.run](../../src/main/java/team/sprintory_backend/sprint/services/SprintReminderJob.java#L41) | `@Scheduled(cron = "0 0 9 * * *", zone = "UTC")` |
| [SprintSnapshotJob.run](../../src/main/java/team/sprintory_backend/sprint/services/SprintSnapshotJob.java#L37) | `@Scheduled(cron = "0 55 23 * * *", zone = "UTC")` |
| [InvitationService.deleteExpired](../../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java#L138) | `@Scheduled(cron = "0 40 3 * * *")` |

## Application listeners

| Handler | Event parameter(s) | Listener annotation |
| --- | --- | --- |
| [ChatEventBroadcaster.afterCommit](../../src/main/java/team/sprintory_backend/chat/events/ChatEventBroadcaster.java#L14) | `ChatChanged` | `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` |
| [ChatEventBroadcaster.broadcastChannel](../../src/main/java/team/sprintory_backend/chat/events/ChatEventBroadcaster.java#L24) | `ChatChannelChanged` | `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L68) | `TaskCreated` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L73) | `TaskAssigned` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L82) | `TaskStatusChanged` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L91) | `TaskAutoMoveSkipped` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L100) | `TaskUnblocked` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L110) | `TaskCommented` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L125) | `Mentioned` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L133) | `ProjectChatMentioned` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L148) | `ProjectMemberAdded` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L155) | `ProjectRolesChanged` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L165) | `AllocationChanged` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L186) | `SprintStarted` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L192) | `SprintCompleted` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L199) | `SprintCancelled` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L208) | `RetroOpened` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L214) | `RetroClosed` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L220) | `RetroMentioned` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L241) | `SprintOverdue` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L250) | `WorkspaceInvited` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L260) | `PasswordReset` | `@EventListener` |
| [NotificationListener.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationListener.java#L266) | `RepeatedLoginFailures` | `@EventListener` |
| [NotificationStreamService.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java#L92) | `NotificationCreated` | `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` |
| [NotificationStreamService.on](../../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java#L106) | `UnreadCountChanged` | `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` |
| [ProjectWorkListener.start](../../src/main/java/team/sprintory_backend/project/live/ProjectWorkListener.java#L28) | `` | `@EventListener(ApplicationReadyEvent.class)` |
| [ReportExportAudit.exported](../../src/main/java/team/sprintory_backend/report/export/ReportExportAudit.java#L26) | `ReportExported` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L41) | `TaskCreated` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L47) | `TaskAssigned` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L54) | `TaskStatusChanged` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L61) | `SprintStarted` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L66) | `SprintCompleted` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L71) | `SprintCancelled` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L76) | `SprintOverdue` | `@EventListener` |
| [SlackEventListener.on](../../src/main/java/team/sprintory_backend/slack/services/SlackEventListener.java#L84) | `ProjectLifecycleChanged` | `@EventListener` |
