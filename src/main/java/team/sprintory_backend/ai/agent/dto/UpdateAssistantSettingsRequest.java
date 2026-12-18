package team.sprintory_backend.ai.agent.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** The whole settings (PUT): {@code monthlyTokenLimit} null means the server's workspace maximum. */
public record UpdateAssistantSettingsRequest(@NotNull Boolean enabled, @Positive Long monthlyTokenLimit) {
}
