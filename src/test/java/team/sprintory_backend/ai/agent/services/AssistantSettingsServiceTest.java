package team.sprintory_backend.ai.agent.services;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** "Available" decides 503 AI_UNAVAILABLE (docs/ai-docs.md §11.2). */
class AssistantSettingsServiceTest {

    @Test
    void availableNeedsAModelAndForOpenAiAKeyAndAModelName() {
        assertFalse(service(false, "none", "", "").available());
        assertFalse(service(true, "openai", "", "gpt-x").available());
        assertFalse(service(true, "openai", "sk-test", "").available());
        assertTrue(service(true, "openai", "sk-test", "gpt-x").available());
        assertTrue(service(true, "fake", "", "").available());
    }

    @SuppressWarnings("unchecked")
    private static AssistantSettingsService service(boolean model, String provider, String key, String name) {
        ObjectProvider<ChatModel> models = mock(ObjectProvider.class);
        when(models.getIfAvailable()).thenReturn(model ? mock(ChatModel.class) : null);
        return new AssistantSettingsService(null, null, null, models, provider, key, name, 5_000_000, 1_000_000);
    }
}
