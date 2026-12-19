package team.sprintory_backend.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.ai.dto.*;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.services.WorkloadService;
import team.sprintory_backend.ai.engine.*;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.ai.repositories.InsightDismissalRepository;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.user.models.User;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InsightService {
    private static final Comparator<Insight> ORDER = Comparator.comparing(Insight::severity).reversed()
            .thenComparing(Comparator.comparingInt(Insight::score).reversed()).thenComparing(Insight::key);
    private static final Map<String, ProjectPermission> ACTIONS = Map.ofEntries(
            Map.entry("REASSIGN_TASK", ProjectPermission.EDIT_TASKS),
            Map.entry("RESCHEDULE_TASK", ProjectPermission.EDIT_TASKS),
            Map.entry("REPRIORITIZE_TASK", ProjectPermission.MANAGE_BACKLOG),
            Map.entry("RAISE_TASK_PRIORITY", ProjectPermission.EDIT_TASKS),
            Map.entry("SPLIT_TASK", ProjectPermission.EDIT_TASKS),
            Map.entry("MOVE_OUT_OF_SPRINT", ProjectPermission.MANAGE_SPRINTS),
            Map.entry("REVIEW_SPRINT_SCOPE", ProjectPermission.MANAGE_SPRINTS),
            Map.entry("RESCHEDULE_MILESTONE", ProjectPermission.MILESTONE_MANAGE),
            Map.entry("ADJUST_ALLOCATION", ProjectPermission.ALLOCATION_MANAGE),
            Map.entry("REVIEW_ASSIGNMENT", ProjectPermission.EDIT_TASKS),
            Map.entry("SET_PRIORITY", ProjectPermission.EDIT_TASKS));
    private final ProjectAccess access;
    private final InsightDismissalRepository dismissals;
    private final List<InsightRule> rules;
    private final PriorityRule priorityRule;
    private final InsightContextLoader contexts;
    private final RiskFactsLoader riskFacts;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InsightListResponse list(User user, long projectId, InsightType type, boolean dismissed) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        LocalDate today = LocalDate.now();
        if (!active(caller)) return new InsightListResponse(List.of(), today);
        Set<String> keys = new HashSet<>(dismissals.keys(user.getId(), projectId));
        var result = compute(user, caller, today).stream()
                .filter(i -> type == null || i.type() == type)
                .filter(i -> keys.contains(i.key()) == dismissed)
                .map(i -> InsightResponse.of(i, allowedActions(caller, i), dismissed)).toList();
        return new InsightListResponse(result, today);
    }

    /** §12.6: the open tasks in the suggested order, or only the suggestions the caller has not dismissed. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<SuggestedPriorityResponse> priorities(User user, long projectId, boolean mismatchesOnly,
                                                              Pageable pageable) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        List<SuggestedPriorityResponse> rows = new ArrayList<>();
        if (active(caller)) {
            Set<String> dismissed = new HashSet<>(dismissals.keys(user.getId(), projectId));
            int position = 0;
            for (var scored : priorityRule.score(contexts.load(user, caller.project(), LocalDate.now()))) {
                position++;
                Insight insight = scored.insight();
                boolean hidden = insight != null && dismissed.contains(insight.key());
                if (mismatchesOnly && (insight == null || hidden)) continue;
                rows.add(SuggestedPriorityResponse.of(position, scored,
                        insight == null ? List.of() : allowedActions(caller, insight), hidden));
            }
        }
        int from = (int) Math.min(pageable.getOffset(), rows.size());
        int to = Math.min(from + pageable.getPageSize(), rows.size());
        return PageResponse.from(new PageImpl<>(rows.subList(from, to), Pageables.withoutSort(pageable), rows.size()));
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void dismiss(User user, long projectId, String key) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        validateKey(key);
        access.requireWritable(caller);
        if (compute(user, caller, LocalDate.now()).stream().noneMatch(i -> i.key().equals(key))) {
            throw new ResourceNotFoundException("Insight not found.");
        }
        dismissals.dismiss(user.getId(), projectId, key);
    }

    @Transactional
    public void undo(User user, long projectId, String key) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        validateKey(key);
        access.requireWritable(caller);
        dismissals.undo(user.getId(), projectId, key);
    }

    private static void validateKey(String key) {
        if (!InsightKeys.valid(key)) throw new BadRequestException("Invalid insight key.");
    }

    private static boolean active(ProjectAccessResult caller) {
        return caller.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
    }

    private List<Insight> compute(User user, ProjectAccessResult caller, LocalDate today) {
        var context = contexts.load(user, caller.project(), today)
                .withRisks(riskFacts.load(caller, user, today, true));
        Map<String, Insight> unique = new LinkedHashMap<>();
        for (InsightRule rule : rules) {
            if (rule.requiresWorkload() && WorkloadService.scope(caller) != AllocationScope.ALL) continue;
            for (Insight insight : rule.evaluate(context)) {
                if (!rule.version().equals(insight.explanation().ruleVersion())) {
                    throw new IllegalStateException("Rule version mismatch");
                }
                if (unique.putIfAbsent(insight.key(), insight) != null) {
                    throw new IllegalStateException("Duplicate insight key");
                }
            }
        }
        return unique.values().stream().sorted(ORDER).toList();
    }

    private static List<SuggestedAction> allowedActions(ProjectAccessResult caller, Insight insight) {
        if (caller.project().getWorkspace().isArchived()) return List.of();
        return insight.suggestedActions().stream()
                .filter(a -> ACTIONS.get(a.type()) == a.requiredPermission() && caller.can(a.requiredPermission()))
                .toList();
    }
}
