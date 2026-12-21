package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.allocation.services.AllocationService;
import team.sprintory_backend.project.models.ProjectPermission;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListProjectAllocationsTool implements AiTool<NoInput> {
    private final AllocationService allocations;
    private final AiSources sources;

    @Override public String name() { return "list_project_allocations"; }
    @Override public String label() { return "Read project allocations"; }
    @Override public String description() { return "Find allocation ids, people, dates, percentages and tasks in this project before editing them."; }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.ALLOCATION_MANAGE; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override public ToolResult execute(AiToolContext c, NoInput i) {
        var all = allocations.list(c.user(), c.projectId()).people().stream()
                .flatMap(person -> person.allocations().stream()).toList();
        return ToolResult.ok(Map.of("allocations", all.stream().limit(ToolResult.MAX_ITEMS).toList(),
                "truncated", all.size() > ToolResult.MAX_ITEMS),
                List.of(sources.project(c, SourceType.WORKLOAD, "Project allocations")));
    }
}
