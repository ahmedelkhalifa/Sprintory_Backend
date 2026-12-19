package team.sprintory_backend.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.ai.engine.DelayRiskRule;
import team.sprintory_backend.ai.engine.InsightContext;
import team.sprintory_backend.ai.models.InsightSeverity;
import team.sprintory_backend.ai.repositories.InsightDismissalRepository;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.user.models.User;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Card markers depend only on the task-risk snapshot, never on the full insight service. */
@Service
@RequiredArgsConstructor
public class TaskRiskService {
    private final ProjectAccess access;
    private final InsightDismissalRepository dismissals;
    private final RiskFactsLoader riskFacts;
    private final DelayRiskRule delayRisk;

    /** Same task calculation, but skip milestone, sprint and history queries for card markers. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<Long, InsightSeverity> taskRiskLevels(User user, long projectId) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        if (caller.project().getLifecycleStatus() != ProjectLifecycleState.ACTIVE) return Map.of();
        var project = caller.project();
        LocalDate today = LocalDate.now();
        var context = new InsightContext(projectId, project.getWorkspace().getId(), project.getWorkspace().getSlug(),
                project.getTemplate(), today, riskFacts.load(caller, user, today, false));
        Set<String> hidden = new HashSet<>(dismissals.keys(user.getId(), projectId));
        Map<Long, InsightSeverity> result = new HashMap<>();
        delayRisk.taskRisks(context).stream().filter(i -> !hidden.contains(i.key()))
                .forEach(i -> result.put(i.subject().id(), i.severity()));
        return result;
    }

}
