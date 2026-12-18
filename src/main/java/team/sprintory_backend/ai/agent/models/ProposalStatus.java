package team.sprintory_backend.ai.agent.models;

/** docs/ai-docs.md §7. Only PENDING can change; every other status is final. */
public enum ProposalStatus {
    PENDING,
    APPLIED,
    CANCELLED,
    FAILED,
    EXPIRED
}
