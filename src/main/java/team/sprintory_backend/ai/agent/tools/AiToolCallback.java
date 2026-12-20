package team.sprintory_backend.ai.agent.tools;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.ai.agent.proposals.ProposalRefusedException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

import java.util.Set;

/**
 * Turns one {@link AiTool} into Spring AI's {@link ToolCallback}: the definition the model sees, and the
 * call our server runs. Every outcome, failures included, goes back to the model as a {@link ToolResult}
 * with our own safe wording; nothing is thrown into Spring AI, whose exception processor would forward
 * raw exception messages (docs/ai-docs.md §6.3).
 */
@Slf4j
final class AiToolCallback<I> implements ToolCallback {

    /** The key of our {@link AiToolContext} in Spring AI's ToolContext map. */
    static final String CONTEXT_KEY = "sprintory.aiToolContext";

    private final AiTool<I> tool;
    private final ToolDefinition definition;
    private final ObjectReader reader;
    private final ObjectMapper mapper;
    private final Validator validator;

    AiToolCallback(AiTool<I> tool, ObjectMapper mapper, Validator validator) {
        this.tool = tool;
        this.definition = ToolDefinition.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(JsonSchemaGenerator.generateForType(tool.inputType()))
                .build();
        this.reader = mapper.readerFor(tool.inputType()).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        this.mapper = mapper;
        this.validator = validator;
    }

    AiTool<I> tool() {
        return tool;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return definition;
    }

    @Override
    public String call(String json) {
        throw new IllegalStateException("Assistant tools run only with their context.");
    }

    @Override
    public String call(String json, ToolContext toolContext) {
        AiToolContext context = (AiToolContext) toolContext.getContext().get(CONTEXT_KEY);
        ToolResult result = run(context, json);
        context.run().record(tool, result);
        return mapper.writeValueAsString(result);
    }

    private ToolResult run(AiToolContext context, String json) {
        try {
            I input = reader.readValue(json == null || json.isBlank() ? "{}" : json);
            Set<ConstraintViolation<I>> violations = validator.validate(input);
            if (!violations.isEmpty()) {
                ConstraintViolation<I> first = violations.iterator().next();
                return ToolResult.error("INVALID_INPUT", "'" + first.getPropertyPath() + "' " + first.getMessage() + ".");
            }
            return tool.execute(context, input);
        } catch (JacksonException e) {
            return ToolResult.error("INVALID_INPUT", "The input does not match the tool's schema.");
        } catch (ResourceNotFoundException e) {
            return ToolResult.error("NOT_FOUND", e.getMessage());
        } catch (AccessDeniedException e) {
            return ToolResult.error("ACCESS_DENIED", "You do not have permission for this.");
        } catch (RuntimeException e) {
            if (ProposalRefusedException.isRefusal(e)) {
                return ToolResult.error("INVALID_INPUT", e.getMessage());
            }
            log.warn("Assistant tool {} failed: {}", tool.name(), e.getClass().getName());
            return ToolResult.error("TOOL_FAILED", "This tool failed. Try another way.");
        }
    }
}
