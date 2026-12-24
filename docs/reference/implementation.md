# Source and test map

The code has one package for each feature. This page lists the controllers, services, repositories and tests of every package, so that you can find where something happens. See [architecture](../architecture.md) for what each kind of class does.

## ai

Main source: [ai/](../../src/main/java/team/sprintory_backend/ai).

| Kind | Classes |
| --- | --- |
| Controller | [AssistantSettingsController](../../src/main/java/team/sprintory_backend/ai/agent/controllers/AssistantSettingsController.java), [ProposalController](../../src/main/java/team/sprintory_backend/ai/agent/controllers/ProposalController.java), [ConversationController](../../src/main/java/team/sprintory_backend/ai/chat/controllers/ConversationController.java), [InsightController](../../src/main/java/team/sprintory_backend/ai/controllers/InsightController.java), [PriorityController](../../src/main/java/team/sprintory_backend/ai/controllers/PriorityController.java), [SummaryController](../../src/main/java/team/sprintory_backend/ai/summary/controllers/SummaryController.java) |
| Service | [ProposalService](../../src/main/java/team/sprintory_backend/ai/agent/proposals/ProposalService.java), [AgentService](../../src/main/java/team/sprintory_backend/ai/agent/services/AgentService.java), [AssistantSettingsService](../../src/main/java/team/sprintory_backend/ai/agent/services/AssistantSettingsService.java), [ConversationService](../../src/main/java/team/sprintory_backend/ai/chat/services/ConversationService.java), [InsightService](../../src/main/java/team/sprintory_backend/ai/services/InsightService.java), [PriorityOrderService](../../src/main/java/team/sprintory_backend/ai/services/PriorityOrderService.java), [TaskRiskService](../../src/main/java/team/sprintory_backend/ai/services/TaskRiskService.java), [SummaryService](../../src/main/java/team/sprintory_backend/ai/summary/services/SummaryService.java) |
| Repository | [AiProposalRepository](../../src/main/java/team/sprintory_backend/ai/agent/repositories/AiProposalRepository.java), [AiUsageRepository](../../src/main/java/team/sprintory_backend/ai/agent/repositories/AiUsageRepository.java), [InsightDismissalRepository](../../src/main/java/team/sprintory_backend/ai/repositories/InsightDismissalRepository.java), [PriorityOrderRepository](../../src/main/java/team/sprintory_backend/ai/repositories/PriorityOrderRepository.java), [TaskFactsRepository](../../src/main/java/team/sprintory_backend/ai/repositories/TaskFactsRepository.java) |

Tests: [InsightIntegrationTest](../../src/test/java/team/sprintory_backend/ai/InsightIntegrationTest.java), [InsightKeysTest](../../src/test/java/team/sprintory_backend/ai/InsightKeysTest.java), [PriorityIntegrationTest](../../src/test/java/team/sprintory_backend/ai/PriorityIntegrationTest.java), [PriorityRuleTest](../../src/test/java/team/sprintory_backend/ai/PriorityRuleTest.java), [AgentIntegrationTest](../../src/test/java/team/sprintory_backend/ai/agent/AgentIntegrationTest.java), [ProposalIntegrationTest](../../src/test/java/team/sprintory_backend/ai/agent/proposals/ProposalIntegrationTest.java), [ProposalTextTest](../../src/test/java/team/sprintory_backend/ai/agent/proposals/ProposalTextTest.java), [AssistantSettingsServiceTest](../../src/test/java/team/sprintory_backend/ai/agent/services/AssistantSettingsServiceTest.java), [AiToolRegistryTest](../../src/test/java/team/sprintory_backend/ai/agent/tools/AiToolRegistryTest.java), [CompactInsightRowsTest](../../src/test/java/team/sprintory_backend/ai/agent/tools/read/CompactInsightRowsTest.java), [ChatAndSummaryIntegrationTest](../../src/test/java/team/sprintory_backend/ai/chat/ChatAndSummaryIntegrationTest.java), [RiskRulesTest](../../src/test/java/team/sprintory_backend/ai/engine/RiskRulesTest.java), [PriorityOrderServiceTest](../../src/test/java/team/sprintory_backend/ai/services/PriorityOrderServiceTest.java), [BasicSummaryTest](../../src/test/java/team/sprintory_backend/ai/summary/services/BasicSummaryTest.java).

## allocation

Main source: [allocation/](../../src/main/java/team/sprintory_backend/allocation).

| Kind | Classes |
| --- | --- |
| Controller | [AllocationController](../../src/main/java/team/sprintory_backend/allocation/controllers/AllocationController.java) |
| Service | [AllocationService](../../src/main/java/team/sprintory_backend/allocation/services/AllocationService.java), [WorkloadService](../../src/main/java/team/sprintory_backend/allocation/services/WorkloadService.java) |
| Repository | [AllocationRepository](../../src/main/java/team/sprintory_backend/allocation/repositories/AllocationRepository.java) |

Tests: [AllocationIntegrationTest](../../src/test/java/team/sprintory_backend/allocation/AllocationIntegrationTest.java), [AllocationLoadTest](../../src/test/java/team/sprintory_backend/allocation/services/AllocationLoadTest.java), [AllocationServiceTest](../../src/test/java/team/sprintory_backend/allocation/services/AllocationServiceTest.java), [WorkloadCalculationTest](../../src/test/java/team/sprintory_backend/allocation/services/WorkloadCalculationTest.java).

## attachment

Main source: [attachment/](../../src/main/java/team/sprintory_backend/attachment).

| Kind | Classes |
| --- | --- |
| Controller | [AttachmentController](../../src/main/java/team/sprintory_backend/attachment/controllers/AttachmentController.java), [ImageController](../../src/main/java/team/sprintory_backend/attachment/controllers/ImageController.java), [ProjectFileController](../../src/main/java/team/sprintory_backend/attachment/controllers/ProjectFileController.java) |
| Service | [AttachmentService](../../src/main/java/team/sprintory_backend/attachment/services/AttachmentService.java), [ImageService](../../src/main/java/team/sprintory_backend/attachment/services/ImageService.java) |
| Repository | [ProjectFileRepository](../../src/main/java/team/sprintory_backend/attachment/repositories/ProjectFileRepository.java), [TaskAttachmentRepository](../../src/main/java/team/sprintory_backend/attachment/repositories/TaskAttachmentRepository.java), [TaskProjectFileRepository](../../src/main/java/team/sprintory_backend/attachment/repositories/TaskProjectFileRepository.java) |

Tests: [AttachmentControllerTest](../../src/test/java/team/sprintory_backend/attachment/controllers/AttachmentControllerTest.java), [AttachmentCleanupJobTest](../../src/test/java/team/sprintory_backend/attachment/services/AttachmentCleanupJobTest.java), [AttachmentFileNamesTest](../../src/test/java/team/sprintory_backend/attachment/services/AttachmentFileNamesTest.java), [AttachmentServiceTest](../../src/test/java/team/sprintory_backend/attachment/services/AttachmentServiceTest.java), [FileTypeDetectorTest](../../src/test/java/team/sprintory_backend/attachment/services/FileTypeDetectorTest.java), [ImageOptimizerTest](../../src/test/java/team/sprintory_backend/attachment/services/ImageOptimizerTest.java), [ImageServiceTest](../../src/test/java/team/sprintory_backend/attachment/services/ImageServiceTest.java), [AttachmentStorageConfigurationTest](../../src/test/java/team/sprintory_backend/attachment/storage/AttachmentStorageConfigurationTest.java), [LocalAttachmentStorageTest](../../src/test/java/team/sprintory_backend/attachment/storage/LocalAttachmentStorageTest.java), [S3AttachmentStorageAwsSmokeTest](../../src/test/java/team/sprintory_backend/attachment/storage/S3AttachmentStorageAwsSmokeTest.java), [S3AttachmentStorageIntegrationTest](../../src/test/java/team/sprintory_backend/attachment/storage/S3AttachmentStorageIntegrationTest.java), [S3AttachmentStorageTest](../../src/test/java/team/sprintory_backend/attachment/storage/S3AttachmentStorageTest.java).

## audit

Main source: [audit/](../../src/main/java/team/sprintory_backend/audit).

| Kind | Classes |
| --- | --- |
| Controller | [AuditLogController](../../src/main/java/team/sprintory_backend/audit/controllers/AuditLogController.java) |
| Service | [AuditLogService](../../src/main/java/team/sprintory_backend/audit/services/AuditLogService.java) |
| Repository | [AuditLogRepository](../../src/main/java/team/sprintory_backend/audit/repositories/AuditLogRepository.java) |

Tests: [AuditLogControllerTest](../../src/test/java/team/sprintory_backend/audit/controllers/AuditLogControllerTest.java), [AuditLogFiltersTest](../../src/test/java/team/sprintory_backend/audit/dto/AuditLogFiltersTest.java), [AuditLogServiceTest](../../src/test/java/team/sprintory_backend/audit/services/AuditLogServiceTest.java).

## calendar

Main source: [calendar/](../../src/main/java/team/sprintory_backend/calendar).

| Kind | Classes |
| --- | --- |
| Controller | [CalendarFeedController](../../src/main/java/team/sprintory_backend/calendar/controllers/CalendarFeedController.java) |
| Service | [CalendarFeedService](../../src/main/java/team/sprintory_backend/calendar/services/CalendarFeedService.java) |
| Repository | [CalendarFeedRepository](../../src/main/java/team/sprintory_backend/calendar/repositories/CalendarFeedRepository.java) |

Tests: [CalendarFeedServiceTest](../../src/test/java/team/sprintory_backend/calendar/services/CalendarFeedServiceTest.java), [CalendarRendererTest](../../src/test/java/team/sprintory_backend/calendar/services/CalendarRendererTest.java).

## chat

Main source: [chat/](../../src/main/java/team/sprintory_backend/chat).

| Kind | Classes |
| --- | --- |
| Controller | [ChatChannelController](../../src/main/java/team/sprintory_backend/chat/controllers/ChatChannelController.java), [ChatHistoryController](../../src/main/java/team/sprintory_backend/chat/controllers/ChatHistoryController.java), [ChatStompController](../../src/main/java/team/sprintory_backend/chat/controllers/ChatStompController.java), [ChatTokenController](../../src/main/java/team/sprintory_backend/chat/controllers/ChatTokenController.java) |
| Service | [ChatChannelService](../../src/main/java/team/sprintory_backend/chat/services/ChatChannelService.java), [ChatService](../../src/main/java/team/sprintory_backend/chat/services/ChatService.java) |
| Repository | [ChatReadRepository](../../src/main/java/team/sprintory_backend/chat/repositories/ChatReadRepository.java), [ProjectChatChannelRepository](../../src/main/java/team/sprintory_backend/chat/repositories/ProjectChatChannelRepository.java), [ProjectChatMessageRepository](../../src/main/java/team/sprintory_backend/chat/repositories/ProjectChatMessageRepository.java) |

Tests: [ChatChannelIntegrationTest](../../src/test/java/team/sprintory_backend/chat/ChatChannelIntegrationTest.java), [ChatChannelMigrationTest](../../src/test/java/team/sprintory_backend/chat/ChatChannelMigrationTest.java), [ChatServiceTest](../../src/test/java/team/sprintory_backend/chat/ChatServiceTest.java), [ChatSocketSecurityTest](../../src/test/java/team/sprintory_backend/chat/ChatSocketSecurityTest.java), [ChatStompControllerTest](../../src/test/java/team/sprintory_backend/chat/controllers/ChatStompControllerTest.java).

## comment

Main source: [comment/](../../src/main/java/team/sprintory_backend/comment).

| Kind | Classes |
| --- | --- |
| Controller | [CommentController](../../src/main/java/team/sprintory_backend/comment/controllers/CommentController.java) |
| Service | [CommentService](../../src/main/java/team/sprintory_backend/comment/services/CommentService.java) |
| Repository | [TaskCommentRepository](../../src/main/java/team/sprintory_backend/comment/repositories/TaskCommentRepository.java) |

Tests: [CommentIntegrationTest](../../src/test/java/team/sprintory_backend/comment/CommentIntegrationTest.java), [CommentControllerTest](../../src/test/java/team/sprintory_backend/comment/controllers/CommentControllerTest.java), [CommentServiceTest](../../src/test/java/team/sprintory_backend/comment/services/CommentServiceTest.java).

## common

Main source: [common/](../../src/main/java/team/sprintory_backend/common).

| Kind | Classes |
| --- | --- |

Tests: [PageablesTest](../../src/test/java/team/sprintory_backend/common/PageablesTest.java), [RichTextParserTest](../../src/test/java/team/sprintory_backend/common/richtext/RichTextParserTest.java).

## config

Main source: [config/](../../src/main/java/team/sprintory_backend/config).

| Kind | Classes |
| --- | --- |

## dependency

Main source: [dependency/](../../src/main/java/team/sprintory_backend/dependency).

| Kind | Classes |
| --- | --- |
| Controller | [DependencyController](../../src/main/java/team/sprintory_backend/dependency/controllers/DependencyController.java) |
| Service | [BlockedStateService](../../src/main/java/team/sprintory_backend/dependency/services/BlockedStateService.java), [DependencyService](../../src/main/java/team/sprintory_backend/dependency/services/DependencyService.java) |
| Repository | [DependencyRepository](../../src/main/java/team/sprintory_backend/dependency/repositories/DependencyRepository.java) |

Tests: [DependencyErrorContractTest](../../src/test/java/team/sprintory_backend/dependency/DependencyErrorContractTest.java), [DependencyGraphTest](../../src/test/java/team/sprintory_backend/dependency/DependencyGraphTest.java), [DependencyIntegrationTest](../../src/test/java/team/sprintory_backend/dependency/DependencyIntegrationTest.java).

## exceptionHandler

Main source: [exceptionHandler/](../../src/main/java/team/sprintory_backend/exceptionHandler).

| Kind | Classes |
| --- | --- |

Tests: [ExceptionHandlerTest](../../src/test/java/team/sprintory_backend/exceptionHandler/ExceptionHandlerTest.java).

## github

Main source: [github/](../../src/main/java/team/sprintory_backend/github).

| Kind | Classes |
| --- | --- |
| Controller | [GitHubIntegrationController](../../src/main/java/team/sprintory_backend/github/controllers/GitHubIntegrationController.java), [GitHubWebhookController](../../src/main/java/team/sprintory_backend/github/controllers/GitHubWebhookController.java) |
| Service | [GitHubIntegrationService](../../src/main/java/team/sprintory_backend/github/services/GitHubIntegrationService.java), [GitHubWebhookService](../../src/main/java/team/sprintory_backend/github/services/GitHubWebhookService.java) |
| Repository | [GitHubLinkRepository](../../src/main/java/team/sprintory_backend/github/repositories/GitHubLinkRepository.java), [GitHubRepositoryConnectionRepository](../../src/main/java/team/sprintory_backend/github/repositories/GitHubRepositoryConnectionRepository.java), [GitHubWebhookDeliveryRepository](../../src/main/java/team/sprintory_backend/github/repositories/GitHubWebhookDeliveryRepository.java) |

Tests: [GitHubEventProcessorTest](../../src/test/java/team/sprintory_backend/github/services/GitHubEventProcessorTest.java), [GitHubIntegrationServiceTest](../../src/test/java/team/sprintory_backend/github/services/GitHubIntegrationServiceTest.java), [GitHubSignatureTest](../../src/test/java/team/sprintory_backend/github/services/GitHubSignatureTest.java), [GitHubWebhookServiceTest](../../src/test/java/team/sprintory_backend/github/services/GitHubWebhookServiceTest.java), [TaskKeyExtractorTest](../../src/test/java/team/sprintory_backend/github/services/TaskKeyExtractorTest.java).

## health

Main source: [health/](../../src/main/java/team/sprintory_backend/health).

| Kind | Classes |
| --- | --- |
| Controller | [ProjectHealthController](../../src/main/java/team/sprintory_backend/health/controllers/ProjectHealthController.java) |
| Service | [ProjectHealthService](../../src/main/java/team/sprintory_backend/health/services/ProjectHealthService.java) |

Tests: [ProjectHealthIntegrationTest](../../src/test/java/team/sprintory_backend/health/ProjectHealthIntegrationTest.java), [ProjectHealthTest](../../src/test/java/team/sprintory_backend/health/services/ProjectHealthTest.java).

## jiraimport

Main source: [jiraimport/](../../src/main/java/team/sprintory_backend/jiraimport).

| Kind | Classes |
| --- | --- |
| Controller | [JiraFormatRepairController](../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraFormatRepairController.java), [JiraImportController](../../src/main/java/team/sprintory_backend/jiraimport/controllers/JiraImportController.java) |
| Service | [JiraFormatRepairService](../../src/main/java/team/sprintory_backend/jiraimport/services/JiraFormatRepairService.java), [JiraImportService](../../src/main/java/team/sprintory_backend/jiraimport/services/JiraImportService.java) |
| Repository | [JiraIssueLinkRepository](../../src/main/java/team/sprintory_backend/jiraimport/repositories/JiraIssueLinkRepository.java), [JiraSprintLinkRepository](../../src/main/java/team/sprintory_backend/jiraimport/repositories/JiraSprintLinkRepository.java) |

Tests: [JiraCsvReaderTest](../../src/test/java/team/sprintory_backend/jiraimport/JiraCsvReaderTest.java), [JiraDescriptionConverterTest](../../src/test/java/team/sprintory_backend/jiraimport/JiraDescriptionConverterTest.java), [JiraImportIntegrationTest](../../src/test/java/team/sprintory_backend/jiraimport/JiraImportIntegrationTest.java).

## mention

Main source: [mention/](../../src/main/java/team/sprintory_backend/mention).

| Kind | Classes |
| --- | --- |
| Controller | [MentionController](../../src/main/java/team/sprintory_backend/mention/controllers/MentionController.java) |
| Service | [MentionService](../../src/main/java/team/sprintory_backend/mention/services/MentionService.java) |

Tests: [MentionIntegrationTest](../../src/test/java/team/sprintory_backend/mention/MentionIntegrationTest.java), [MentionControllerTest](../../src/test/java/team/sprintory_backend/mention/controllers/MentionControllerTest.java), [MentionServiceTest](../../src/test/java/team/sprintory_backend/mention/services/MentionServiceTest.java).

## milestone

Main source: [milestone/](../../src/main/java/team/sprintory_backend/milestone).

| Kind | Classes |
| --- | --- |
| Controller | [MilestoneController](../../src/main/java/team/sprintory_backend/milestone/controllers/MilestoneController.java) |
| Service | [MilestoneService](../../src/main/java/team/sprintory_backend/milestone/services/MilestoneService.java) |
| Repository | [MilestoneRepository](../../src/main/java/team/sprintory_backend/milestone/repositories/MilestoneRepository.java) |

Tests: [MilestoneIntegrationTest](../../src/test/java/team/sprintory_backend/milestone/MilestoneIntegrationTest.java), [MilestoneControllerTest](../../src/test/java/team/sprintory_backend/milestone/controllers/MilestoneControllerTest.java), [MilestoneProgressTest](../../src/test/java/team/sprintory_backend/milestone/dto/MilestoneProgressTest.java), [MilestoneRequestValidationTest](../../src/test/java/team/sprintory_backend/milestone/dto/MilestoneRequestValidationTest.java), [MilestoneStatusTest](../../src/test/java/team/sprintory_backend/milestone/models/MilestoneStatusTest.java), [MilestoneServiceTest](../../src/test/java/team/sprintory_backend/milestone/services/MilestoneServiceTest.java).

## notification

Main source: [notification/](../../src/main/java/team/sprintory_backend/notification).

| Kind | Classes |
| --- | --- |
| Controller | [NotificationController](../../src/main/java/team/sprintory_backend/notification/controllers/NotificationController.java), [NotificationPreferenceController](../../src/main/java/team/sprintory_backend/notification/controllers/NotificationPreferenceController.java), [TaskWatchController](../../src/main/java/team/sprintory_backend/notification/controllers/TaskWatchController.java) |
| Service | [DefaultEmailService](../../src/main/java/team/sprintory_backend/notification/email/DefaultEmailService.java), [EmailService](../../src/main/java/team/sprintory_backend/notification/email/EmailService.java), [EmailOutboxService](../../src/main/java/team/sprintory_backend/notification/services/EmailOutboxService.java), [NotificationPreferenceService](../../src/main/java/team/sprintory_backend/notification/services/NotificationPreferenceService.java), [NotificationService](../../src/main/java/team/sprintory_backend/notification/services/NotificationService.java), [NotificationStreamService](../../src/main/java/team/sprintory_backend/notification/services/NotificationStreamService.java), [TaskWatcherService](../../src/main/java/team/sprintory_backend/notification/services/TaskWatcherService.java) |
| Repository | [EmailOutboxRepository](../../src/main/java/team/sprintory_backend/notification/repositories/EmailOutboxRepository.java), [NotificationPreferenceRepository](../../src/main/java/team/sprintory_backend/notification/repositories/NotificationPreferenceRepository.java), [NotificationRepository](../../src/main/java/team/sprintory_backend/notification/repositories/NotificationRepository.java), [TaskWatcherRepository](../../src/main/java/team/sprintory_backend/notification/repositories/TaskWatcherRepository.java) |

Tests: [NotificationIntegrationTest](../../src/test/java/team/sprintory_backend/notification/NotificationIntegrationTest.java), [NotificationControllerTest](../../src/test/java/team/sprintory_backend/notification/controllers/NotificationControllerTest.java), [NotificationPreferenceControllerTest](../../src/test/java/team/sprintory_backend/notification/controllers/NotificationPreferenceControllerTest.java), [TaskWatchControllerTest](../../src/test/java/team/sprintory_backend/notification/controllers/TaskWatchControllerTest.java), [NotificationRequestValidationTest](../../src/test/java/team/sprintory_backend/notification/dto/NotificationRequestValidationTest.java), [DefaultEmailServiceTest](../../src/test/java/team/sprintory_backend/notification/email/DefaultEmailServiceTest.java), [EmailTemplateFactoryTest](../../src/test/java/team/sprintory_backend/notification/email/EmailTemplateFactoryTest.java), [EmailTemplateRendererTest](../../src/test/java/team/sprintory_backend/notification/email/EmailTemplateRendererTest.java), [SmtpEmailSenderTest](../../src/test/java/team/sprintory_backend/notification/email/SmtpEmailSenderTest.java), [EmailOutboxServiceTest](../../src/test/java/team/sprintory_backend/notification/services/EmailOutboxServiceTest.java), [EmailOutboxWorkerTest](../../src/test/java/team/sprintory_backend/notification/services/EmailOutboxWorkerTest.java), [NotificationEmailsTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationEmailsTest.java), [NotificationListenerTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationListenerTest.java), [NotificationMessagesTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationMessagesTest.java), [NotificationPreferenceServiceTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationPreferenceServiceTest.java), [NotificationServiceTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationServiceTest.java), [NotificationStreamServiceTest](../../src/test/java/team/sprintory_backend/notification/services/NotificationStreamServiceTest.java), [TaskWatcherServiceTest](../../src/test/java/team/sprintory_backend/notification/services/TaskWatcherServiceTest.java).

## project

Main source: [project/](../../src/main/java/team/sprintory_backend/project).

| Kind | Classes |
| --- | --- |
| Controller | [ProjectCharterController](../../src/main/java/team/sprintory_backend/project/charter/controllers/ProjectCharterController.java), [ProjectBoardColumnController](../../src/main/java/team/sprintory_backend/project/controllers/ProjectBoardColumnController.java), [ProjectController](../../src/main/java/team/sprintory_backend/project/controllers/ProjectController.java), [ProjectLifecycleController](../../src/main/java/team/sprintory_backend/project/controllers/ProjectLifecycleController.java), [HandoverController](../../src/main/java/team/sprintory_backend/project/handover/HandoverController.java), [ProjectWorkStreamController](../../src/main/java/team/sprintory_backend/project/live/ProjectWorkStreamController.java) |
| Service | [ProjectCharterService](../../src/main/java/team/sprintory_backend/project/charter/services/ProjectCharterService.java), [HandoverService](../../src/main/java/team/sprintory_backend/project/handover/HandoverService.java), [ProjectBoardService](../../src/main/java/team/sprintory_backend/project/services/ProjectBoardService.java), [ProjectLifecycleService](../../src/main/java/team/sprintory_backend/project/services/ProjectLifecycleService.java), [ProjectService](../../src/main/java/team/sprintory_backend/project/services/ProjectService.java) |
| Repository | [CharterGoalRepository](../../src/main/java/team/sprintory_backend/project/charter/repositories/CharterGoalRepository.java), [CharterHistoryRepository](../../src/main/java/team/sprintory_backend/project/charter/repositories/CharterHistoryRepository.java), [CharterStakeholderRepository](../../src/main/java/team/sprintory_backend/project/charter/repositories/CharterStakeholderRepository.java), [ProjectCharterRepository](../../src/main/java/team/sprintory_backend/project/charter/repositories/ProjectCharterRepository.java), [HandoverJobRepository](../../src/main/java/team/sprintory_backend/project/handover/HandoverJobRepository.java), [ProjectBoardColumnRepository](../../src/main/java/team/sprintory_backend/project/repositories/ProjectBoardColumnRepository.java), [ProjectBoardRepository](../../src/main/java/team/sprintory_backend/project/repositories/ProjectBoardRepository.java), [ProjectMemberRepository](../../src/main/java/team/sprintory_backend/project/repositories/ProjectMemberRepository.java), [ProjectRepository](../../src/main/java/team/sprintory_backend/project/repositories/ProjectRepository.java), [ProjectClosureRepository](../../src/main/java/team/sprintory_backend/project/services/ProjectClosureRepository.java) |

Tests: [ProjectBoardCreationIntegrationTest](../../src/test/java/team/sprintory_backend/project/ProjectBoardCreationIntegrationTest.java), [ProjectCharterIntegrationTest](../../src/test/java/team/sprintory_backend/project/charter/ProjectCharterIntegrationTest.java), [ProjectCharterRequestValidationTest](../../src/test/java/team/sprintory_backend/project/charter/ProjectCharterRequestValidationTest.java), [ProjectBoardColumnControllerTest](../../src/test/java/team/sprintory_backend/project/controllers/ProjectBoardColumnControllerTest.java), [ProjectControllerTest](../../src/test/java/team/sprintory_backend/project/controllers/ProjectControllerTest.java), [BoardColumnValidationTest](../../src/test/java/team/sprintory_backend/project/dto/BoardColumnValidationTest.java), [RoleRequestValidationTest](../../src/test/java/team/sprintory_backend/project/dto/RoleRequestValidationTest.java), [ProjectLifecycleIntegrationTest](../../src/test/java/team/sprintory_backend/project/handover/ProjectLifecycleIntegrationTest.java), [ProjectWorkNotificationIntegrationTest](../../src/test/java/team/sprintory_backend/project/live/ProjectWorkNotificationIntegrationTest.java), [ProjectWorkStreamsTest](../../src/test/java/team/sprintory_backend/project/live/ProjectWorkStreamsTest.java), [ProjectRoleTest](../../src/test/java/team/sprintory_backend/project/models/ProjectRoleTest.java), [ProjectTemplateTest](../../src/test/java/team/sprintory_backend/project/models/ProjectTemplateTest.java), [ProjectAccessTest](../../src/test/java/team/sprintory_backend/project/services/ProjectAccessTest.java), [ProjectBoardServiceTest](../../src/test/java/team/sprintory_backend/project/services/ProjectBoardServiceTest.java), [ProjectServiceTest](../../src/test/java/team/sprintory_backend/project/services/ProjectServiceTest.java), [ProjectBoardStrategiesTest](../../src/test/java/team/sprintory_backend/project/strategy/ProjectBoardStrategiesTest.java).

## report

Main source: [report/](../../src/main/java/team/sprintory_backend/report).

| Kind | Classes |
| --- | --- |
| Controller | [ReportController](../../src/main/java/team/sprintory_backend/report/controllers/ReportController.java), [ReportExportController](../../src/main/java/team/sprintory_backend/report/controllers/ReportExportController.java) |
| Service | [ReportExportService](../../src/main/java/team/sprintory_backend/report/export/ReportExportService.java), [ProgressReportService](../../src/main/java/team/sprintory_backend/report/services/ProgressReportService.java), [SprintReportService](../../src/main/java/team/sprintory_backend/report/services/SprintReportService.java), [WorkloadHistoryService](../../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryService.java) |
| Calculator | [ProgressReportCalculator](../../src/main/java/team/sprintory_backend/report/services/ProgressReportCalculator.java), [SprintReportCalculator](../../src/main/java/team/sprintory_backend/report/services/SprintReportCalculator.java), [WorkloadHistoryCalculator](../../src/main/java/team/sprintory_backend/report/services/WorkloadHistoryCalculator.java) |
| Repository | [ProgressReportRepository](../../src/main/java/team/sprintory_backend/report/repositories/ProgressReportRepository.java), [SprintReportRepository](../../src/main/java/team/sprintory_backend/report/repositories/SprintReportRepository.java) |

Tests: [ReportExportIntegrationTest](../../src/test/java/team/sprintory_backend/report/ReportExportIntegrationTest.java), [ReportIntegrationTest](../../src/test/java/team/sprintory_backend/report/ReportIntegrationTest.java), [PdfReportLayoutTest](../../src/test/java/team/sprintory_backend/report/export/PdfReportLayoutTest.java), [ReportExportServiceTest](../../src/test/java/team/sprintory_backend/report/export/ReportExportServiceTest.java), [ReportExporterTest](../../src/test/java/team/sprintory_backend/report/export/ReportExporterTest.java), [ProgressReportCalculatorTest](../../src/test/java/team/sprintory_backend/report/services/ProgressReportCalculatorTest.java), [ReportAccessTest](../../src/test/java/team/sprintory_backend/report/services/ReportAccessTest.java), [SprintReportCalculatorTest](../../src/test/java/team/sprintory_backend/report/services/SprintReportCalculatorTest.java), [WorkloadHistoryCalculatorTest](../../src/test/java/team/sprintory_backend/report/services/WorkloadHistoryCalculatorTest.java).

## retro

Main source: [retro/](../../src/main/java/team/sprintory_backend/retro).

| Kind | Classes |
| --- | --- |
| Controller | [RetroController](../../src/main/java/team/sprintory_backend/retro/controllers/RetroController.java) |
| Service | [RetroService](../../src/main/java/team/sprintory_backend/retro/services/RetroService.java) |
| Repository | [RetroActionRepository](../../src/main/java/team/sprintory_backend/retro/repositories/RetroActionRepository.java), [RetroItemRepository](../../src/main/java/team/sprintory_backend/retro/repositories/RetroItemRepository.java), [RetroVoteRepository](../../src/main/java/team/sprintory_backend/retro/repositories/RetroVoteRepository.java), [RetrospectiveRepository](../../src/main/java/team/sprintory_backend/retro/repositories/RetrospectiveRepository.java) |

Tests: [RetroIntegrationTest](../../src/test/java/team/sprintory_backend/retro/RetroIntegrationTest.java), [RetroControllerTest](../../src/test/java/team/sprintory_backend/retro/controllers/RetroControllerTest.java), [RetroServiceTest](../../src/test/java/team/sprintory_backend/retro/services/RetroServiceTest.java).

## schedule

Main source: [schedule/](../../src/main/java/team/sprintory_backend/schedule).

| Kind | Classes |
| --- | --- |
| Controller | [ScheduleController](../../src/main/java/team/sprintory_backend/schedule/controllers/ScheduleController.java) |
| Service | [ScheduleService](../../src/main/java/team/sprintory_backend/schedule/services/ScheduleService.java) |
| Repository | [ScheduleRepository](../../src/main/java/team/sprintory_backend/schedule/repositories/ScheduleRepository.java) |

Tests: [ScheduleIntegrationTest](../../src/test/java/team/sprintory_backend/schedule/ScheduleIntegrationTest.java), [ScheduleFiltersTest](../../src/test/java/team/sprintory_backend/schedule/api/ScheduleFiltersTest.java), [ScheduleConflictsTest](../../src/test/java/team/sprintory_backend/schedule/services/ScheduleConflictsTest.java).

## search

Main source: [search/](../../src/main/java/team/sprintory_backend/search).

| Kind | Classes |
| --- | --- |
| Controller | [UniversalSearchController](../../src/main/java/team/sprintory_backend/search/controllers/UniversalSearchController.java) |
| Service | [UniversalSearchService](../../src/main/java/team/sprintory_backend/search/services/UniversalSearchService.java) |
| Repository | [UniversalSearchRepository](../../src/main/java/team/sprintory_backend/search/repositories/UniversalSearchRepository.java) |

Tests: [UniversalSearchIntegrationTest](../../src/test/java/team/sprintory_backend/search/UniversalSearchIntegrationTest.java), [UniversalSearchControllerTest](../../src/test/java/team/sprintory_backend/search/controllers/UniversalSearchControllerTest.java), [UniversalSearchFiltersTest](../../src/test/java/team/sprintory_backend/search/dto/UniversalSearchFiltersTest.java), [UniversalSearchServiceTest](../../src/test/java/team/sprintory_backend/search/services/UniversalSearchServiceTest.java).

## security

Main source: [security/](../../src/main/java/team/sprintory_backend/security).

| Kind | Classes |
| --- | --- |
| Controller | [AuthController](../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java) |
| Service | [AuthService](../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java), [OneTimeTokenService](../../src/main/java/team/sprintory_backend/security/auth/services/OneTimeTokenService.java), [RefreshTokenService](../../src/main/java/team/sprintory_backend/security/auth/services/RefreshTokenService.java), [JwtService](../../src/main/java/team/sprintory_backend/security/jwt/JwtService.java), [AppOidcUserService](../../src/main/java/team/sprintory_backend/security/oauth2/AppOidcUserService.java), [AppUserDetailsService](../../src/main/java/team/sprintory_backend/security/userdetails/AppUserDetailsService.java) |
| Repository | [OneTimeTokenRepository](../../src/main/java/team/sprintory_backend/security/auth/repositories/OneTimeTokenRepository.java), [RefreshTokenRepository](../../src/main/java/team/sprintory_backend/security/auth/repositories/RefreshTokenRepository.java), [CookieAuthorizationRequestRepository](../../src/main/java/team/sprintory_backend/security/oauth2/CookieAuthorizationRequestRepository.java) |

Tests: [AuthControllerTest](../../src/test/java/team/sprintory_backend/security/auth/controllers/AuthControllerTest.java), [AuthRequestValidationTest](../../src/test/java/team/sprintory_backend/security/auth/dto/AuthRequestValidationTest.java), [AuthServiceTest](../../src/test/java/team/sprintory_backend/security/auth/services/AuthServiceTest.java), [LoginFailureTrackerTest](../../src/test/java/team/sprintory_backend/security/auth/services/LoginFailureTrackerTest.java), [OneTimeTokenServiceTest](../../src/test/java/team/sprintory_backend/security/auth/services/OneTimeTokenServiceTest.java).

## slack

Main source: [slack/](../../src/main/java/team/sprintory_backend/slack).

| Kind | Classes |
| --- | --- |
| Controller | [SlackController](../../src/main/java/team/sprintory_backend/slack/controllers/SlackController.java) |
| Service | [SlackService](../../src/main/java/team/sprintory_backend/slack/services/SlackService.java) |
| Repository | [SlackChannelRepository](../../src/main/java/team/sprintory_backend/slack/repositories/SlackChannelRepository.java) |

Tests: [SlackEventListenerTest](../../src/test/java/team/sprintory_backend/slack/services/SlackEventListenerTest.java), [SlackFileClientTest](../../src/test/java/team/sprintory_backend/slack/services/SlackFileClientTest.java), [SlackIntegrationTest](../../src/test/java/team/sprintory_backend/slack/services/SlackIntegrationTest.java), [SlackMessagesTest](../../src/test/java/team/sprintory_backend/slack/services/SlackMessagesTest.java), [SlackOAuthFileCredentialsTest](../../src/test/java/team/sprintory_backend/slack/services/SlackOAuthFileCredentialsTest.java).

## sprint

Main source: [sprint/](../../src/main/java/team/sprintory_backend/sprint).

| Kind | Classes |
| --- | --- |
| Controller | [SprintController](../../src/main/java/team/sprintory_backend/sprint/controllers/SprintController.java) |
| Service | [SprintService](../../src/main/java/team/sprintory_backend/sprint/services/SprintService.java) |
| Calculator | [BurndownCalculator](../../src/main/java/team/sprintory_backend/sprint/services/BurndownCalculator.java), [SprintCapacityCalculator](../../src/main/java/team/sprintory_backend/sprint/services/SprintCapacityCalculator.java) |
| Repository | [SprintAvailabilityRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintAvailabilityRepository.java), [SprintCommitmentRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintCommitmentRepository.java), [SprintDailySnapshotRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintDailySnapshotRepository.java), [SprintOutcomeRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintOutcomeRepository.java), [SprintRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintRepository.java), [SprintScopeChangeRepository](../../src/main/java/team/sprintory_backend/sprint/repositories/SprintScopeChangeRepository.java) |

Tests: [BurndownVelocityIntegrationTest](../../src/test/java/team/sprintory_backend/sprint/BurndownVelocityIntegrationTest.java), [SprintCapacityCalculatorTest](../../src/test/java/team/sprintory_backend/sprint/SprintCapacityCalculatorTest.java), [SprintPlanningIntegrationTest](../../src/test/java/team/sprintory_backend/sprint/SprintPlanningIntegrationTest.java), [SprintRequestValidationTest](../../src/test/java/team/sprintory_backend/sprint/SprintRequestValidationTest.java), [SprintControllerTest](../../src/test/java/team/sprintory_backend/sprint/controllers/SprintControllerTest.java), [BurndownCalculatorTest](../../src/test/java/team/sprintory_backend/sprint/services/BurndownCalculatorTest.java), [SprintReminderJobTest](../../src/test/java/team/sprintory_backend/sprint/services/SprintReminderJobTest.java), [SprintServiceTest](../../src/test/java/team/sprintory_backend/sprint/services/SprintServiceTest.java), [SprintSnapshotJobTest](../../src/test/java/team/sprintory_backend/sprint/services/SprintSnapshotJobTest.java).

## task

Main source: [task/](../../src/main/java/team/sprintory_backend/task).

| Kind | Classes |
| --- | --- |
| Controller | [SubtaskController](../../src/main/java/team/sprintory_backend/task/controllers/SubtaskController.java), [TaskController](../../src/main/java/team/sprintory_backend/task/controllers/TaskController.java) |
| Service | [SubtaskService](../../src/main/java/team/sprintory_backend/task/services/SubtaskService.java), [TaskApiService](../../src/main/java/team/sprintory_backend/task/services/TaskApiService.java), [TaskStatusHistoryService](../../src/main/java/team/sprintory_backend/task/services/TaskStatusHistoryService.java) |
| Repository | [TaskHistoryRepository](../../src/main/java/team/sprintory_backend/task/repositories/TaskHistoryRepository.java), [TaskRepository](../../src/main/java/team/sprintory_backend/task/repositories/TaskRepository.java) |

Tests: [TaskHistoryIntegrationTest](../../src/test/java/team/sprintory_backend/task/TaskHistoryIntegrationTest.java), [TaskHistoryMigrationIntegrationTest](../../src/test/java/team/sprintory_backend/task/TaskHistoryMigrationIntegrationTest.java), [TaskIntegrationTest](../../src/test/java/team/sprintory_backend/task/TaskIntegrationTest.java), [TaskRestorationSubtasksIntegrationTest](../../src/test/java/team/sprintory_backend/task/TaskRestorationSubtasksIntegrationTest.java), [TaskHistoryOrderTest](../../src/test/java/team/sprintory_backend/task/api/TaskHistoryOrderTest.java), [TaskListOrderTest](../../src/test/java/team/sprintory_backend/task/api/TaskListOrderTest.java), [TaskSearchFiltersTest](../../src/test/java/team/sprintory_backend/task/api/TaskSearchFiltersTest.java), [SubtaskControllerTest](../../src/test/java/team/sprintory_backend/task/controllers/SubtaskControllerTest.java), [TaskControllerTest](../../src/test/java/team/sprintory_backend/task/controllers/TaskControllerTest.java), [SubtaskRequestValidationTest](../../src/test/java/team/sprintory_backend/task/dto/SubtaskRequestValidationTest.java), [TaskRequestJsonTest](../../src/test/java/team/sprintory_backend/task/dto/TaskRequestJsonTest.java), [TaskRequestValidationTest](../../src/test/java/team/sprintory_backend/task/dto/TaskRequestValidationTest.java), [SubtaskServiceTest](../../src/test/java/team/sprintory_backend/task/services/SubtaskServiceTest.java), [TaskApiServiceTest](../../src/test/java/team/sprintory_backend/task/services/TaskApiServiceTest.java), [TaskRanksTest](../../src/test/java/team/sprintory_backend/task/services/TaskRanksTest.java), [TaskStatusHistoryServiceTest](../../src/test/java/team/sprintory_backend/task/services/TaskStatusHistoryServiceTest.java).

## team

Main source: [team/](../../src/main/java/team/sprintory_backend/team).

| Kind | Classes |
| --- | --- |
| Controller | [TeamController](../../src/main/java/team/sprintory_backend/team/controllers/TeamController.java) |
| Service | [TeamService](../../src/main/java/team/sprintory_backend/team/services/TeamService.java) |
| Repository | [TeamMemberRepository](../../src/main/java/team/sprintory_backend/team/repositories/TeamMemberRepository.java), [TeamRepository](../../src/main/java/team/sprintory_backend/team/repositories/TeamRepository.java) |

Tests: [TeamControllerTest](../../src/test/java/team/sprintory_backend/team/controllers/TeamControllerTest.java), [TeamServiceTest](../../src/test/java/team/sprintory_backend/team/services/TeamServiceTest.java).

## timelog

Main source: [timelog/](../../src/main/java/team/sprintory_backend/timelog).

| Kind | Classes |
| --- | --- |
| Controller | [TimeEntryController](../../src/main/java/team/sprintory_backend/timelog/controllers/TimeEntryController.java) |
| Service | [TimeEntryService](../../src/main/java/team/sprintory_backend/timelog/services/TimeEntryService.java), [TimeReportService](../../src/main/java/team/sprintory_backend/timelog/services/TimeReportService.java) |
| Repository | [TimeEntryRepository](../../src/main/java/team/sprintory_backend/timelog/repositories/TimeEntryRepository.java), [TimeReportRepository](../../src/main/java/team/sprintory_backend/timelog/repositories/TimeReportRepository.java) |

Tests: [TimeEntryIntegrationTest](../../src/test/java/team/sprintory_backend/timelog/TimeEntryIntegrationTest.java), [TimeEntryRulesTest](../../src/test/java/team/sprintory_backend/timelog/TimeEntryRulesTest.java).

## user

Main source: [user/](../../src/main/java/team/sprintory_backend/user).

| Kind | Classes |
| --- | --- |
| Repository | [UserRepository](../../src/main/java/team/sprintory_backend/user/repositories/UserRepository.java) |

## workspace

Main source: [workspace/](../../src/main/java/team/sprintory_backend/workspace).

| Kind | Classes |
| --- | --- |
| Controller | [InvitationController](../../src/main/java/team/sprintory_backend/workspace/controllers/InvitationController.java), [WorkspaceController](../../src/main/java/team/sprintory_backend/workspace/controllers/WorkspaceController.java) |
| Service | [InvitationService](../../src/main/java/team/sprintory_backend/workspace/services/InvitationService.java), [WorkspaceService](../../src/main/java/team/sprintory_backend/workspace/services/WorkspaceService.java) |
| Repository | [WorkspaceInvitationRepository](../../src/main/java/team/sprintory_backend/workspace/repositories/WorkspaceInvitationRepository.java), [WorkspaceMemberRepository](../../src/main/java/team/sprintory_backend/workspace/repositories/WorkspaceMemberRepository.java), [WorkspaceRepository](../../src/main/java/team/sprintory_backend/workspace/repositories/WorkspaceRepository.java) |

Tests: [WorkspaceDataIntegrationTest](../../src/test/java/team/sprintory_backend/workspace/WorkspaceDataIntegrationTest.java), [WorkspaceControllerTest](../../src/test/java/team/sprintory_backend/workspace/controllers/WorkspaceControllerTest.java), [WorkspaceRequestValidationTest](../../src/test/java/team/sprintory_backend/workspace/dto/WorkspaceRequestValidationTest.java), [InvitationServiceTest](../../src/test/java/team/sprintory_backend/workspace/services/InvitationServiceTest.java), [SlugGeneratorTest](../../src/test/java/team/sprintory_backend/workspace/services/SlugGeneratorTest.java), [WorkspaceServiceTest](../../src/test/java/team/sprintory_backend/workspace/services/WorkspaceServiceTest.java).

## Cross-feature test files

- [AbstractIntegrationTest](../../src/test/java/team/sprintory_backend/AbstractIntegrationTest.java)
- [AttachmentHttpIntegrationTest](../../src/test/java/team/sprintory_backend/AttachmentHttpIntegrationTest.java)
- [ChatStompIntegrationTest](../../src/test/java/team/sprintory_backend/ChatStompIntegrationTest.java)
- [OpenApiDocsIntegrationTest](../../src/test/java/team/sprintory_backend/OpenApiDocsIntegrationTest.java)
- [PostgresTestConfiguration](../../src/test/java/team/sprintory_backend/PostgresTestConfiguration.java)
- [ProjectFileHttpIntegrationTest](../../src/test/java/team/sprintory_backend/ProjectFileHttpIntegrationTest.java)
- [SprintoryBackendApplicationTests](../../src/test/java/team/sprintory_backend/SprintoryBackendApplicationTests.java)
