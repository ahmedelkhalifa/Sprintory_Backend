package team.sprintory_backend.ai.agent.tools.read;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiTool;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.agent.tools.NoInput;
import team.sprintory_backend.ai.agent.tools.ToolKind;
import team.sprintory_backend.ai.agent.tools.ToolResult;
import team.sprintory_backend.ai.models.SourceType;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.project.dto.ProjectMemberResponse;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.services.ProjectService;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ListMembersTool implements AiTool<NoInput> {

    /** A member as tools return it: no email, because tool results are sent to the provider. */
    record Member(Long userId, String name, List<ProjectRole> roles) {
        static Member of(ProjectMemberResponse member) {
            return new Member(member.userId(), member.firstName() + " " + member.lastName(),
                    member.roles().stream().sorted().toList());
        }
    }

    private final ProjectService projects;
    private final AiSources sources;

    @Override public String name() { return "list_members"; }
    @Override public String label() { return "Listed the project members"; }
    @Override public String description() {
        return "List the people in this project with their user ids and project roles. "
                + "To find one person by name, use find_member instead.";
    }
    @Override public ToolKind kind() { return ToolKind.READ; }
    @Override public ProjectPermission requiredPermission() { return ProjectPermission.VIEW_WORK; }
    @Override public Class<NoInput> inputType() { return NoInput.class; }

    @Override
    public ToolResult execute(AiToolContext context, NoInput input) {
        return result(context, projects.listMembers(context.user(), context.projectId(), null,
                PageRequest.of(0, ToolResult.MAX_ITEMS)), sources);
    }

    /** Shared with find_member. */
    static ToolResult result(AiToolContext context, PageResponse<ProjectMemberResponse> page, AiSources sources) {
        List<Member> members = page.content().stream().map(Member::of).toList();
        return ToolResult.ok(Map.of("members", members, "truncated", page.totalElements() > members.size()),
                List.of(sources.project(context, SourceType.PROJECT, "Project members")));
    }
}
