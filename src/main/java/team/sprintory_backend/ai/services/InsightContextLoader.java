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
import team.sprintory_backend.dependency.services.BlockedStateService;
import team.sprintory_backend.dependency.services.DependencyGraph;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
    private final BlockedStateService blockedState;
    private final MilestoneService milestoneService;
    private final SprintService sprintService;

    public InsightContext load(User user, Project project, LocalDate today) {
        return new InsightContext(project.getId(), project.getWorkspace().getId(), project.getWorkspace().getSlug(),
                project.getTemplate(), today, sprintService.activeSprintStatus(project.getId()).orElse(null),
                openTasks(user, project.getId()));
    }

    private List<TaskFacts> openTasks(User user, Long projectId) {
        Map<Long, OpenTask> open = new LinkedHashMap<>();
        taskFacts.findOpenTasks(projectId).forEach(task -> open.put(task.getId(), task));

        // Only links between open tasks: nothing waits behind a done one, so it ends the chain.
        Map<Long, List<Long>> blocks = new HashMap<>();
        for (TaskDependency link : dependencies.findByProjectIdOrderByIdAsc(projectId)) {
            if (open.containsKey(link.getBlockerId()) && open.containsKey(link.getBlockedId())) {
                blocks.computeIfAbsent(link.getBlockerId(), id -> new ArrayList<>()).add(link.getBlockedId());
            }
        }
        var blockers = blockedState.openBlockers(open.keySet());
        Map<Long, MilestoneFacts> milestones = new HashMap<>();
        milestoneService.list(user, projectId).milestones().forEach(m -> milestones.put(m.id(),
                new MilestoneFacts(m.id(), m.name(), m.targetDate(), m.status())));

        return open.values().stream().map(t -> new TaskFacts(t.getId(), t.getTaskKey(), t.getTitle(), t.getType(),
                t.getPriority(), t.getStatusName(), t.getDueDate(), t.getCreatedAt().toLocalDate(),
                t.getBacklogRank(), t.getSprintId(), milestones.get(t.getMilestoneId()),
                blockers.getOrDefault(t.getId(), List.of()).stream()
                        .map(b -> new TaskRef(b.id(), b.key(), b.title())).toList(),
                DependencyGraph.reachable(blocks, t.getId()).stream().map(open::get)
                        .map(b -> new TaskRef(b.getId(), b.getTaskKey(), b.getTitle())).toList())).toList();
    }
}
