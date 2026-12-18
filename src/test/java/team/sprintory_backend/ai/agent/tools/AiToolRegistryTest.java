package team.sprintory_backend.ai.agent.tools;

import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import team.sprintory_backend.project.models.ProjectPermission;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiToolRegistryTest {

    @Test
    @SuppressWarnings("unchecked")
    void twoToolsWithOneNameFailAtStartup() {
        ObjectProvider<AiTool<?>> tools = mock(ObjectProvider.class);
        when(tools.orderedStream()).thenReturn(Stream.of(tool("search_tasks"), tool("search_tasks")));

        assertThrows(IllegalStateException.class,
                () -> new AiToolRegistry(tools, JsonMapper.builder().build(), mock(Validator.class)));
    }

    private static AiTool<NoInput> tool(String name) {
        return new AiTool<>() {
            public String name() { return name; }
            public String label() { return name; }
            public String description() { return "Test tool."; }
            public ToolKind kind() { return ToolKind.READ; }
            public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
            public Class<NoInput> inputType() { return NoInput.class; }
            public ToolResult execute(AiToolContext context, NoInput input) { return ToolResult.ok(null, List.of()); }
        };
    }
}
