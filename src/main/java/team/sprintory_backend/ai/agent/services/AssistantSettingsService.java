package team.sprintory_backend.ai.agent.services;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.ai.agent.dto.AssistantSettingsResponse;
import team.sprintory_backend.ai.agent.dto.AssistantUsageResponse;
import team.sprintory_backend.ai.agent.dto.UpdateAssistantSettingsRequest;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.repositories.AiUsageRepository;
import team.sprintory_backend.ai.agent.repositories.AiUsageRepository.UsageRow;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Whether the assistant may answer (provider and monthly budget, used by {@link AgentService}), and the
 * workspace admin's settings and usage endpoints (docs/ai-docs.md §11.5, §11.8).
 */
@Service
public class AssistantSettingsService {

    private final WorkspaceAccess access;
    private final AiUsageRepository usage;
    private final AuditLogService audit;
    private final ObjectProvider<ChatModel> chatModels;
    private final String provider;
    private final String apiKey;
    private final String model;
    private final long serverMonthlyTokens;
    private final long workspaceMonthlyTokens;

    public AssistantSettingsService(WorkspaceAccess access, AiUsageRepository usage, AuditLogService audit,
                                    ObjectProvider<ChatModel> chatModels,
                                    @Value("${spring.ai.model.chat}") String provider,
                                    @Value("${spring.ai.openai.api-key:}") String apiKey,
                                    @Value("${spring.ai.openai.chat.model:}") String model,
                                    @Value("${app.ai.server-monthly-tokens}") long serverMonthlyTokens,
                                    @Value("${app.ai.workspace-monthly-tokens}") long workspaceMonthlyTokens) {
        this.access = access;
        this.usage = usage;
        this.audit = audit;
        this.chatModels = chatModels;
        this.provider = provider;
        this.apiKey = apiKey;
        this.model = model;
        this.serverMonthlyTokens = serverMonthlyTokens;
        this.workspaceMonthlyTokens = workspaceMonthlyTokens;
    }

    /** True when a model exists and, for OpenAI, the key and model are set (docs/ai-docs.md §11.2). */
    public boolean available() {
        return chatModels.getIfAvailable() != null
                && (!"openai".equals(provider) || (!apiKey.isBlank() && !model.isBlank()));
    }

    /** Checked once before each answer: workspace and server month (UTC). */
    public void requireBudget(Workspace workspace) {
        Instant from = monthStart(YearMonth.now(ZoneOffset.UTC));
        if (usage.tokensOfWorkspaceSince(workspace.getId(), from) >= effectiveLimit(workspace)
                || usage.tokensSince(from) >= serverMonthlyTokens) {
            throw AiException.budgetExceeded();
        }
    }

    @Transactional(readOnly = true)
    public AssistantSettingsResponse get(User user, Long workspaceId) {
        return settings(access.requireAdmin(workspaceId, user).getWorkspace());
    }

    /** A real change is audited; saving the same values writes nothing. */
    @Transactional
    public AssistantSettingsResponse update(User user, Long workspaceId, UpdateAssistantSettingsRequest request) {
        Workspace workspace = access.requireActiveAdmin(workspaceId, user).getWorkspace();
        Long limit = request.monthlyTokenLimit();
        if (limit != null && limit > workspaceMonthlyTokens) {
            throw new BadRequestException("The limit cannot be above " + workspaceMonthlyTokens + " tokens.");
        }
        List<AuditChange> changes = new ArrayList<>();
        if (workspace.isAiEnabled() != request.enabled()) {
            changes.add(AuditChange.of("enabled", String.valueOf(workspace.isAiEnabled()),
                    String.valueOf(request.enabled())));
            workspace.setAiEnabled(request.enabled());
        }
        if (!Objects.equals(workspace.getAiMonthlyTokenLimit(), limit)) {
            changes.add(AuditChange.of("monthlyTokenLimit", limitText(workspace.getAiMonthlyTokenLimit()),
                    limitText(limit)));
            workspace.setAiMonthlyTokenLimit(limit);
        }
        if (!changes.isEmpty()) {
            audit.record(workspace, user, AuditAction.AI_SETTINGS_UPDATED, AuditTarget.workspace(workspace), null,
                    changes.toArray(AuditChange[]::new));
        }
        return settings(workspace);
    }

    @Transactional(readOnly = true)
    public AssistantUsageResponse usage(User user, Long workspaceId) {
        Workspace workspace = access.requireAdmin(workspaceId, user).getWorkspace();
        YearMonth month = YearMonth.now(ZoneOffset.UTC);
        Instant from = monthStart(month);
        List<AssistantUsageResponse.ProjectUsage> byProject = usage.byProjectSince(workspace.getId(), from).stream()
                .map(r -> new AssistantUsageResponse.ProjectUsage(r.getId(), nameOr(r, "Deleted project"),
                        r.getCalls(), r.getPromptTokens(), r.getCompletionTokens(), total(r)))
                .toList();
        List<AssistantUsageResponse.UserUsage> byUser = usage.byUserSince(workspace.getId(), from).stream()
                .map(r -> new AssistantUsageResponse.UserUsage(r.getId(), nameOr(r, "Deleted user"),
                        r.getCalls(), r.getPromptTokens(), r.getCompletionTokens(), total(r)))
                .toList();
        long totalTokens = byProject.stream().mapToLong(AssistantUsageResponse.ProjectUsage::totalTokens).sum();
        return new AssistantUsageResponse(month.toString(), totalTokens, effectiveLimit(workspace), byProject, byUser);
    }

    private AssistantSettingsResponse settings(Workspace workspace) {
        YearMonth month = YearMonth.now(ZoneOffset.UTC);
        Instant from = monthStart(month);
        return new AssistantSettingsResponse(workspace.isAiEnabled(), workspace.getAiMonthlyTokenLimit(),
                effectiveLimit(workspace), workspaceMonthlyTokens, usage.tokensOfWorkspaceSince(workspace.getId(), from),
                usage.tokensSince(from) >= serverMonthlyTokens, available(), month.toString());
    }

    /** The workspace's own limit, never above the server's workspace maximum (which may have been lowered). */
    private long effectiveLimit(Workspace workspace) {
        Long own = workspace.getAiMonthlyTokenLimit();
        return own == null ? workspaceMonthlyTokens : Math.min(own, workspaceMonthlyTokens);
    }

    private static Instant monthStart(YearMonth month) {
        return month.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static String limitText(Long limit) {
        return limit == null ? "maximum" : String.valueOf(limit);
    }

    private static String nameOr(UsageRow row, String fallback) {
        return row.getName() == null || row.getName().isBlank() ? fallback : row.getName().trim();
    }

    private static long total(UsageRow row) {
        return row.getPromptTokens() + row.getCompletionTokens();
    }
}
