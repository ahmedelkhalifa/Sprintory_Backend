package team.sprintory_backend.ai.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import team.sprintory_backend.ai.agent.dto.AgentAnswer;
import team.sprintory_backend.ai.agent.dto.AgentMessage;
import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.models.InsightSource;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ChatDtos {
    private ChatDtos() {}

    public record RenameRequest(@NotBlank @Size(max = 120) String title) {}
    public record QuestionRequest(@NotBlank @Size(max = 2000) String message) {}
    public record ConversationResponse(UUID id, long projectId, String title, Instant createdAt,
                                       Instant lastMessageAt, Instant expiresAt) {}
    public record ProposalResponse(UUID id, long projectId, ProposalStatus status, String actionType,
                                   JsonNode parameters, JsonNode preview, boolean destructive, String confirmationText,
                                   JsonNode confirmations, JsonNode sources, String failureReason,
                                   Instant createdAt, Instant expiresAt) {}
    public record MessageResponse(UUID id, UUID conversationId, AgentMessage.Role role, String text,
                                  List<InsightSource> sources, List<AgentRun.Step> steps,
                                  List<UUID> proposalIds, List<ProposalResponse> proposals,
                                  AgentAnswer.StopReason stopReason, Instant createdAt) {}
    public record ChatTurnResponse(ConversationResponse conversation, MessageResponse userMessage,
                                   MessageResponse assistantMessage) {}
}
