package team.sprintory_backend.ai.agent.tools;

import team.sprintory_backend.ai.models.InsightSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Everything one answer's tool calls produced: the steps, the sources of successful results
 * (deduplicated, in order of first use) and the proposals created (docs/ai-docs.md §11.3).
 * Synchronized because the waiting request thread reads it when the time limit ends the wait.
 */
public final class AgentRun {

    public record Step(String tool, String label, ToolResult.Status status) { }

    private final List<Step> steps = new ArrayList<>();
    private final Set<InsightSource> sources = new LinkedHashSet<>();
    private final List<UUID> proposalIds = new ArrayList<>();

    synchronized void record(AiTool<?> tool, ToolResult result) {
        steps.add(new Step(tool.name(), tool.label(), result.status()));
        if (result.status() == ToolResult.Status.OK) sources.addAll(result.sources());
    }

    /** Called by ProposalService for every proposal it stores. */
    public synchronized void addProposal(UUID proposalId) {
        proposalIds.add(proposalId);
    }

    public synchronized List<Step> steps() {
        return List.copyOf(steps);
    }

    public synchronized List<InsightSource> sources() {
        return List.copyOf(sources);
    }

    public synchronized List<UUID> proposalIds() {
        return List.copyOf(proposalIds);
    }
}
