package team.sprintory_backend.ai.agent.proposals;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.dto.MilestoneTasksRequest;
import team.sprintory_backend.milestone.dto.TaskMilestoneRequest;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.repositories.ProjectBoardColumnRepository;
import team.sprintory_backend.sprint.dto.MoveSprintTaskRequest;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the task actions share: reading names for the card, and the calls for a task's sprint and milestone.
 * An unknown id gives no name here; the service refuses it in the dry run with its own message.
 */
@Component
@RequiredArgsConstructor
class TaskProposals {

    private final TaskRepository tasks;
    private final ProjectBoardColumnRepository columns;
    private final SprintRepository sprints;
    private final MilestoneRepository milestones;
    private final SprintService sprintService;
    private final MilestoneService milestoneService;
    private final ProposalText text;
    private final RichTextParser richText;
    private final AiSources sources;
    private final Validator validator;

    Task task(AiToolContext context, Long taskId) {
        return tasks.findByIdAndProjectId(taskId, context.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    /** The rules on the normal request: controllers check them with @Valid, and this call has no controller. */
    <T> T valid(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            ConstraintViolation<T> first = violations.iterator().next();
            throw new BadRequestException("'" + first.getPropertyPath() + "' " + first.getMessage() + ".");
        }
        return request;
    }

    /** Null for nobody. */
    String people(AiToolContext context, Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return null;
        Map<Long, String> names = text.memberNames(context);
        return userIds.stream().map(id -> names.getOrDefault(id, String.valueOf(id)))
                .collect(Collectors.joining(", "));
    }

    String column(AiToolContext context, Long columnId) {
        return columnId == null ? null : columns.findByIdAndBoardProjectId(columnId, context.projectId())
                .map(ProjectBoardColumn::getName).orElse(null);
    }

    String sprint(AiToolContext context, Long sprintId) {
        return sprintId == null ? null : sprints.findById(sprintId)
                .filter(sprint -> sprint.getProject().getId().equals(context.projectId()))
                .map(Sprint::getName).orElse(null);
    }

    String milestone(AiToolContext context, Long milestoneId) {
        return milestoneId == null ? null : milestones.findByIdAndProjectId(milestoneId, context.projectId())
                .map(Milestone::getName).orElse(null);
    }

    /** Labels in a fixed order, so the same labels always compare as equal; null for none. */
    static String joined(Collection<String> labels) {
        return labels == null || labels.isEmpty() ? null
                : labels.stream().map(String::trim).distinct().sorted().collect(Collectors.joining(", "));
    }

    String plainText(String description) {
        return richText.plainTextOf(description);
    }

    /** Last in the sprint, so a batch keeps its order; null moves the task to the backlog. */
    void moveToSprint(AiToolContext context, Long taskId, Long sprintId) {
        Sprint current = task(context, taskId).getSprint();
        if (Objects.equals(current == null ? null : current.getId(), sprintId)) return;
        List<Task> planned = sprintId == null ? List.of()
                : tasks.findBySprintIdAndParentIsNullOrderBySprintPositionAscIdAsc(sprintId);
        Long last = planned.isEmpty() ? null : planned.get(planned.size() - 1).getId();
        sprintService.move(context.user(), context.projectId(), new MoveSprintTaskRequest(taskId, sprintId, last));
    }

    /** Null unlinks the task. */
    void setMilestone(AiToolContext context, Long taskId, Long milestoneId) {
        if (milestoneId == null) {
            milestoneService.setTaskMilestone(context.user(), taskId, new TaskMilestoneRequest(null));
        } else {
            milestoneService.linkTasks(context.user(), milestoneId, new MilestoneTasksRequest(List.of(taskId)));
        }
    }

    ProposalAction.Applied applied(AiToolContext context, TaskResponse task) {
        return new ProposalAction.Applied(sources.task(context, task.id(), task.key() + " " + task.title()),
                task.wipWarning() == null ? null : task.wipWarning().message());
    }
}
