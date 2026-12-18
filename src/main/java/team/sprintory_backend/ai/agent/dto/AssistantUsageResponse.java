package team.sprintory_backend.ai.agent.dto;

import java.util.List;

/** This UTC month's assistant use of a workspace, by project and by person (docs/ai-docs.md §11.8). */
public record AssistantUsageResponse(String month, long totalTokens, long effectiveLimit,
                                     List<ProjectUsage> byProject, List<UserUsage> byUser) {

    public record ProjectUsage(Long projectId, String projectName, long calls, long promptTokens,
                               long completionTokens, long totalTokens) { }

    public record UserUsage(Long userId, String name, long calls, long promptTokens, long completionTokens,
                            long totalTokens) { }
}
