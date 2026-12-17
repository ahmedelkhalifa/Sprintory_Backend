package team.sprintory_backend.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.ai.dto.*;
import team.sprintory_backend.ai.engine.*;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.ai.repositories.InsightDismissalRepository;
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
    private static final Map<String, ProjectPermission> ACTIONS = Map.of(
            "REASSIGN_TASK", ProjectPermission.EDIT_TASKS,
            "RESCHEDULE_TASK", ProjectPermission.EDIT_TASKS,
            "REPRIORITIZE_TASK", ProjectPermission.MANAGE_BACKLOG);
    private final ProjectAccess access;
    private final InsightDismissalRepository dismissals;
    private final List<InsightRule> rules;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InsightListResponse list(User user, long projectId, InsightType type, boolean dismissed) {
        var caller = requireMember(user, projectId);
        LocalDate today = LocalDate.now();
        if (!active(caller)) return new InsightListResponse(List.of(), today);
        Set<String> keys = new HashSet<>(dismissals.keys(user.getId(), projectId));
        var result = compute(caller, today).stream()
                .filter(i -> type == null || i.type() == type)
                .filter(i -> keys.contains(i.key()) == dismissed)
                .map(i -> InsightResponse.of(i, allowedActions(caller, i), dismissed)).toList();
        return new InsightListResponse(result, today);
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void dismiss(User user, long projectId, String key) {
        var caller = requireMember(user, projectId);
        validateKey(key);
        access.requireWritable(caller);
        if (compute(caller, LocalDate.now()).stream().noneMatch(i -> i.key().equals(key))) {
            throw new ResourceNotFoundException("Insight not found.");
        }
        dismissals.dismiss(user.getId(), projectId, key);
    }

    @Transactional
    public void undo(User user, long projectId, String key) {
        var caller = requireMember(user, projectId);
        validateKey(key);
        access.requireWritable(caller);
        dismissals.undo(user.getId(), projectId, key);
    }

    private ProjectAccessResult requireMember(User user, long projectId) {
        var caller = access.requireVisible(projectId, user);
        if (caller.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        if (!caller.can(ProjectPermission.VIEW_WORK)) throw new AccessDeniedException("Project permission required: VIEW_WORK");
        return caller;
    }

    private static void validateKey(String key) {
        if (!InsightKeys.valid(key)) throw new BadRequestException("Invalid insight key.");
    }

    private static boolean active(ProjectAccessResult caller) {
        return caller.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
    }

    private List<Insight> compute(ProjectAccessResult caller, LocalDate today) {
        var project = caller.project();
        var context = new InsightContext(project.getId(), project.getWorkspace().getId(),
                project.getWorkspace().getSlug(), project.getTemplate(), today);
        Map<String, Insight> unique = new LinkedHashMap<>();
        for (InsightRule rule : rules) {
            if (rule.requiresWorkload() && !caller.can(ProjectPermission.ALLOCATION_VIEW_ALL)) continue;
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
