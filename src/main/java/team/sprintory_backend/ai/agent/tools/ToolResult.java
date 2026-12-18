package team.sprintory_backend.ai.agent.tools;

import com.fasterxml.jackson.annotation.JsonInclude;
import team.sprintory_backend.ai.models.InsightSource;

import java.util.List;

/**
 * What a tool returns to the model, as JSON (docs/ai-docs.md §6.3). Lists in {@code data} hold at most
 * {@link #MAX_ITEMS} items; {@code sources} name only what was returned.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ToolResult(Status status, Object data, List<InsightSource> sources, Error error) {

    public static final int MAX_ITEMS = 50;

    public enum Status { OK, ERROR }

    public record Error(String code, String message) { }

    public static ToolResult ok(Object data, List<InsightSource> sources) {
        return new ToolResult(Status.OK, data, List.copyOf(sources), null);
    }

    public static ToolResult error(String code, String message) {
        return new ToolResult(Status.ERROR, null, List.of(), new Error(code, message));
    }
}
