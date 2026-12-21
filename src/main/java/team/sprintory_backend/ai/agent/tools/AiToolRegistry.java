package team.sprintory_backend.ai.agent.tools;

import jakarta.validation.Validator;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import team.sprintory_backend.project.services.ProjectAccessResult;
import tools.jackson.databind.ObjectMapper;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every {@link AiTool} bean, and which of them one caller may use (docs/ai-docs.md §6.2). Only the
 * returned callbacks are attached to a request, so a tool the caller may not use does not exist for the model.
 */
@Component
public class AiToolRegistry {

    private final List<AiToolCallback<?>> callbacks;

    public AiToolRegistry(ObjectProvider<AiTool<?>> tools, ObjectMapper mapper, Validator validator) {
        Set<String> names = new HashSet<>();
        this.callbacks = tools.orderedStream()
                .<AiToolCallback<?>>map(tool -> {
                    if (!names.add(tool.name())) {
                        throw new IllegalStateException("Two assistant tools are named " + tool.name() + ".");
                    }
                    return new AiToolCallback<>(tool, mapper, validator);
                })
                .toList();
    }

    /** Available tools; closed projects permit the authorized reopen action only, in addition to reads. */
    public List<ToolCallback> callbacksFor(ProjectAccessResult access) {
        return callbacks.stream()
                .filter(c -> c.tool().available(access))
                .<ToolCallback>map(c -> c)
                .toList();
    }

    /** The ToolContext map that carries the caller to every tool of one answer. */
    public static Map<String, Object> toolContext(AiToolContext context) {
        return Map.of(AiToolCallback.CONTEXT_KEY, context);
    }
}
