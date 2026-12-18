package team.sprintory_backend.ai.agent.dto;

/**
 * A workspace's assistant settings and this month's use (docs/ai-docs.md §11.8). {@code monthlyTokenLimit}
 * null means the maximum; {@code month} is the UTC month, e.g. "2026-12".
 */
public record AssistantSettingsResponse(boolean enabled, Long monthlyTokenLimit, long effectiveLimit,
                                        long maximumLimit, long usedTokens, boolean serverLimitReached,
                                        boolean available, String month) {
}
