package team.sprintory_backend.ai.agent.dto;

import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.models.InsightSource;

import java.util.List;
import java.util.UUID;

/** What one answer returns (docs/ai-docs.md §11.3). */
public record AgentAnswer(String text, List<InsightSource> sources, List<AgentRun.Step> steps,
                          List<UUID> proposalIds, StopReason stopReason) {

    public enum StopReason { COMPLETED, TOOL_LIMIT, TIME_LIMIT }
}
