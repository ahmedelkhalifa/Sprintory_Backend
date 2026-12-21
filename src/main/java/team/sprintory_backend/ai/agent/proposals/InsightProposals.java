package team.sprintory_backend.ai.agent.proposals;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import team.sprintory_backend.ai.agent.dto.CreateProposalRequest;
import team.sprintory_backend.ai.agent.dto.CreateProposalRequest.Parameters;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.proposals.management.ReorderBacklogAction;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.User;

import java.util.List;

/**
 * Turns an insight's suggested action into a proposal, without the LLM (docs/ai-docs.md §15.6). Only actions
 * that say exactly what to change on a task are possible; the others open their page.
 */
@Service
@RequiredArgsConstructor
public class InsightProposals {

    private final ProjectAccess projectAccess;
    private final TaskApiService tasks;
    private final ProposalService proposals;
    private final UpdateTasksAction updateTasks;
    private final ReorderBacklogAction reorderBacklog;

    public ProposalResponse create(User user, Long projectId, CreateProposalRequest request) {
        if ("REPRIORITIZE_TASK".equals(request.type())) {
            AiToolContext context = new AiToolContext(user,
                    projectAccess.requireMember(projectId, user, ProjectPermission.MANAGE_BACKLOG), new AgentRun());
            Parameters parameters = request.parameters();
            if (!"TOP".equals(parameters.position())) throw new BadRequestException("Only TOP is a suggested backlog position.");
            return proposals.create(context, reorderBacklog, List.of(new ReorderBacklogAction.Item(
                    required(parameters.taskId(), "taskId"), ReorderBacklogAction.Position.TOP, null)));
        }
        AiToolContext context = new AiToolContext(user,
                projectAccess.requireMember(projectId, user, ProjectPermission.EDIT_TASKS), new AgentRun());
        Parameters parameters = request.parameters();
        UpdateTasksAction.Item item = switch (request.type()) {
            case "SET_PRIORITY" -> item(parameters, required(parameters.priority(), "priority"), null);
            case "RAISE_TASK_PRIORITY" -> item(parameters, oneHigher(task(context, parameters)), null);
            case "REASSIGN_TASK" -> item(parameters, null, onlyAssignee(task(context, parameters), parameters));
            default -> throw new BadRequestException("This action cannot be applied here.");
        };
        return proposals.create(context, updateTasks, List.of(item));
    }

    private static TaskPriority oneHigher(TaskResponse task) {
        if (task.priority() == TaskPriority.HIGHEST) {
            throw new BadRequestException(task.key() + " already has the highest priority.");
        }
        // Declared from HIGHEST to LOWEST.
        return TaskPriority.values()[task.priority().ordinal() - 1];
    }

    /** With several assignees, whom to replace is the user's choice (§13.4). */
    private static List<Long> onlyAssignee(TaskResponse task, Parameters parameters) {
        if (task.assigneeIds().size() > 1) {
            throw new BadRequestException(task.key()
                    + " has several assignees. Open the task to choose whom to replace.");
        }
        return List.of(required(parameters.assigneeId(), "assigneeId"));
    }

    private TaskResponse task(AiToolContext context, Parameters parameters) {
        return tasks.get(context.user(), context.projectId(), required(parameters.taskId(), "taskId"));
    }

    private static UpdateTasksAction.Item item(Parameters parameters, TaskPriority priority, List<Long> assigneeIds) {
        return new UpdateTasksAction.Item(required(parameters.taskId(), "taskId"), null, null, priority, null, null,
                assigneeIds, null, null, null, null, null, null, null, null);
    }

    private static <T> T required(T value, String name) {
        if (value == null) throw new BadRequestException("'" + name + "' is required for this action.");
        return value;
    }
}
