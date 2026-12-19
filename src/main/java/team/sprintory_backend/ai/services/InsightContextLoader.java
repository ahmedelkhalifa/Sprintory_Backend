package team.sprintory_backend.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.engine.InsightContext;
import team.sprintory_backend.ai.engine.TaskFacts;
import team.sprintory_backend.ai.engine.TaskFacts.MilestoneFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.repositories.TaskFactsRepository;
import team.sprintory_backend.ai.repositories.TaskFactsRepository.OpenTask;
import team.sprintory_backend.dependency.models.TaskDependency;
import team.sprintory_backend.dependency.repositories.DependencyRepository;
import team.sprintory_backend.dependency.services.DependencyGraph;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the facts the rules need (docs/ai-docs.md §4), with the same few queries for any number of
 * tasks. Runs in the caller's transaction, after its access check.
 */
@Component
@RequiredArgsConstructor
public class InsightContextLoader {

    private final TaskFactsRepository taskFacts;
    private final DependencyRepository dependencies;
    private final MilestoneService milestoneService;
    private final SprintService sprintService;

    public InsightContext load(User user, Project project, LocalDate today) {
        return new InsightContext(project.getId(), project.getWorkspace().getId(), project.getWorkspace().getSlug(),
                project.getTemplate(), today, sprintService.activeSprintStatus(project.getId()).orElse(null),
                openTasks(user, project.getId()));
    }

    private List<TaskFacts> openTasks(User user, Long projectId) {
        List<OpenTask> open = taskFacts.findOpenTasks(projectId);
        Map<Long, TaskRef> refs = new HashMap<>();
        open.forEach(t -> refs.put(t.getId(), new TaskRef(t.getId(), t.getTaskKey(), t.getTitle())));

        // Only links between open tasks: nothing waits behind a done one, so it ends the chain. A task
        // is therefore blocked exactly when BlockedStateService says so. Its query is not used here:
        // with 1,000 task ids it took seconds, and these two lists already hold the answer.
        Map<Long, List<Long>> blocks = new HashMap<>();
        Map<Long, List<TaskRef>> blockers = new HashMap<>();
        for (TaskDependency link : dependencies.findByProjectIdOrderByIdAsc(projectId)) {
            TaskRef blocker = refs.get(link.getBlockerId());
            if (blocker == null || !refs.containsKey(link.getBlockedId())) continue;
            blocks.computeIfAbsent(link.getBlockerId(), id -> new ArrayList<>()).add(link.getBlockedId());
            blockers.computeIfAbsent(link.getBlockedId(), id -> new ArrayList<>()).add(blocker);
        }
        blockers.values().forEach(list -> list.sort(Comparator.comparing(TaskRef::key)));

        Map<Long, MilestoneFacts> milestones = new HashMap<>();
        milestoneService.list(user, projectId).milestones().forEach(m -> milestones.put(m.id(),
                new MilestoneFacts(m.id(), m.name(), m.targetDate(), m.status())));

        return open.stream().filter(t -> t.getSprintStatus() == null || !t.getSprintStatus().isEnded())
                .map(t -> new TaskFacts(t.getId(), t.getTaskKey(), t.getTitle(), t.getType(), t.getPriority(),
                        t.getStatusName(), t.getDueDate(), t.getCreatedAt().toLocalDate(), t.getBacklogRank(),
                        t.getSprintId(), milestones.get(t.getMilestoneId()),
                        blockers.getOrDefault(t.getId(), List.of()),
                        DependencyGraph.reachable(blocks, t.getId()).stream().map(refs::get).toList()))
                .toList();
    }
}
