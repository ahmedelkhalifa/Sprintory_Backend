package team.sprintory_backend.ai.agent.services;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import team.sprintory_backend.ai.agent.models.AiUsage;
import team.sprintory_backend.ai.agent.repositories.AiUsageRepository;

import java.time.Instant;

/**
 * One answer's limits inside Spring AI's tool loop (docs/ai-docs.md §11.4–11.5). Ordered right after
 * {@link ToolCallingAdvisor}, so it runs once per model call: before each call it refuses a new round
 * after the deadline; after each call it saves that call's token usage. Created per answer.
 */
final class AgentAdvisor implements CallAdvisor {

    /** The deadline passed before a new round could start. */
    static final class DeadlineReached extends RuntimeException {
        DeadlineReached() {
            super(null, null, false, false);
        }
    }

    private final Instant deadline;
    private final AiUsageRepository usage;
    private final Long workspaceId;
    private final Long projectId;
    private final Long userId;

    AgentAdvisor(Instant deadline, AiUsageRepository usage, Long workspaceId, Long projectId, Long userId) {
        this.deadline = deadline;
        this.usage = usage;
        this.workspaceId = workspaceId;
        this.projectId = projectId;
        this.userId = userId;
    }

    @Override
    public String getName() {
        return "Sprintory agent limits";
    }

    @Override
    public int getOrder() {
        return ToolCallingAdvisor.DEFAULT_ORDER + 1;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        if (Instant.now().isAfter(deadline)) throw new DeadlineReached();
        ChatClientResponse response = chain.nextCall(request);
        ChatResponseMetadata meta = response.chatResponse().getMetadata();
        Usage tokens = meta.getUsage();
        // Spring Data's save opens its own short transaction: the row stays even if the answer fails later.
        usage.save(new AiUsage(null, workspaceId, projectId, userId,
                meta.getModel() == null || meta.getModel().isBlank() ? "unknown" : meta.getModel(),
                orZero(tokens.getPromptTokens()), orZero(tokens.getCompletionTokens()), Instant.now()));
        return response;
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }
}
