package team.sprintory_backend.ai.agent.tools;

/** docs/ai-docs.md §6.1: READ returns data; WRITE only stores a PENDING proposal and is never offered in read-only projects. */
public enum ToolKind {
    READ,
    WRITE
}
