package team.sprintory_backend.ai.agent.services;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Scripted replies instead of a real provider: {@code AI_PROVIDER=fake} for local frontend work, and the
 * tests (docs/ai-docs.md §11.11). Spring AI builds no ChatModel for "fake", so this bean fills the gap.
 */
@Component
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "fake")
public class FakeChatModel implements ChatModel {

    static final String DEFAULT_ANSWER = "This is the fake assistant. Set AI_PROVIDER=openai for real answers.";

    private final Deque<ChatResponse> script = new ConcurrentLinkedDeque<>();
    private final List<Prompt> prompts = new CopyOnWriteArrayList<>();

    /** Queue a final text answer. */
    public void reply(String text, int promptTokens, int completionTokens) {
        script.add(response(AssistantMessage.builder().content(text).build(), promptTokens, completionTokens));
    }

    /** Queue a request to run one tool with these JSON arguments. */
    public void callTool(String toolName, String argumentsJson, int promptTokens, int completionTokens) {
        var call = new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function", toolName, argumentsJson);
        script.add(response(AssistantMessage.builder().content("").toolCalls(List.of(call)).build(),
                promptTokens, completionTokens));
    }

    /** Every prompt received since {@link #clear()}, so tests can see what reached the model. */
    public List<Prompt> prompts() {
        return List.copyOf(prompts);
    }

    /** Forget whatever a previous test left unused. */
    public void clear() {
        script.clear();
        prompts.clear();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        ChatResponse next = script.poll();
        return next != null ? next : response(AssistantMessage.builder().content(DEFAULT_ANSWER).build(), 0, 0);
    }

    /**
     * Tool-calling options, so ChatClient attaches the tools and the ToolCallingAdvisor runs the loop: it skips
     * itself for plain ChatOptions. Spring AI 2.0 reads {@code getOptions()}; {@code getDefaultOptions()} is deprecated.
     */
    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }

    private static ChatResponse response(AssistantMessage message, int promptTokens, int completionTokens) {
        return new ChatResponse(List.of(new Generation(message)), ChatResponseMetadata.builder()
                .model("fake")
                .usage(new DefaultUsage(promptTokens, completionTokens))
                .build());
    }
}
