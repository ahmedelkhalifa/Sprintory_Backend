package team.sprintory_backend.project.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.sprint.models.SprintStatus;

/** Values are copied at completion. No live entity references, even after a project reopens. */
public record ProjectClosureSummary(Long projectId, String projectKey, String projectName, ProjectTemplate template,
        LocalDate startDate, LocalDate endDate, Instant completedAt, Long completedById, String completedBy,
        CompleteProjectRequest.OpenTasks openTasks, String lessonsLearned, List<Member> members,
        long deliveredTasks, long notDeliveredTasks, long deliveredSubtasks, long notDeliveredSubtasks,
        List<TaskResult> tasks, List<SprintResult> sprints, Double averageVelocity, int averageOf) {
    public record Member(Long userId, String name, Set<ProjectRole> roles) {}
    public record TaskResult(Long id, String key, String title, Long parentTaskId, String status,
                             boolean delivered, boolean closedAsWontDo) {}
    public record SprintResult(Long id, String name, SprintStatus status, LocalDate startDate, LocalDate endDate,
                               Instant completedAt, Integer committedPoints, Integer completedPoints) {}
    public record Saved(Long id, ProjectClosureSummary summary) {}
}
