package team.sprintory_backend.task.services;

import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;

import java.util.*;
import java.util.function.Function;

/** Resolve all IDs before editing the managed collection. Keep only newly added users for notifications. */
final class TaskAssignees {
    private TaskAssignees() {}

    static Set<User> resolve(List<Long> ids, Long legacyId, boolean clear, Function<Long, User> lookup) {
        if ((ids != null && legacyId != null) || (clear && (ids != null || legacyId != null)))
            throw new BadRequestException("Choose one assignment format.");
        List<Long> requested = ids != null ? ids : legacyId != null ? List.of(legacyId) : List.of();
        Set<User> result = new LinkedHashSet<>();
        Set<Long> seen = new HashSet<>();
        for (Long id : requested) {
            if (id == null || id <= 0) throw new BadRequestException("Assignee IDs must be positive.");
            if (seen.add(id)) result.add(lookup.apply(id));
        }
        return result;
    }

    static List<User> update(Task task, List<Long> ids, Long legacyId, boolean clear, Function<Long, User> lookup) {
        if (ids == null && legacyId == null && !clear) return List.of();
        Set<User> target = resolve(ids, legacyId, clear, lookup);
        Set<Long> oldIds = new HashSet<>();
        task.getAssignees().forEach(user -> oldIds.add(user.getId()));
        Set<Long> newIds = new HashSet<>();
        target.forEach(user -> newIds.add(user.getId()));
        if (oldIds.equals(newIds)) return List.of();
        List<User> added = target.stream().filter(user -> !oldIds.contains(user.getId())).toList();
        task.getAssignees().removeIf(user -> !newIds.contains(user.getId()));
        task.getAssignees().addAll(added);
        task.setUpdatedAt(java.time.LocalDateTime.now());
        return added;
    }
}
