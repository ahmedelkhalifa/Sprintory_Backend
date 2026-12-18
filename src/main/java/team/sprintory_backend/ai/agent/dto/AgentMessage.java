package team.sprintory_backend.ai.agent.dto;

/** One earlier turn of the conversation that PMP-199 passes to the agent, without Spring AI types. */
public record AgentMessage(Role role, String text) {

    public enum Role { USER, ASSISTANT }
}
