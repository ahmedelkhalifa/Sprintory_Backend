package team.sprintory_backend.dependency.services;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure directed graph of blocker -> blocked links. */
public final class DependencyGraph {
    private DependencyGraph() {}

    /** Everything {@code start} blocks, directly or through other nodes, nearest first. */
    public static List<Long> reachable(Map<Long, List<Long>> edges, Long start) {
        Set<Long> seen = new LinkedHashSet<>(Set.of(start));
        Deque<Long> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            for (Long next : edges.getOrDefault(queue.removeFirst(), List.of())) {
                if (seen.add(next)) queue.addLast(next);
            }
        }
        seen.remove(start);
        return List.copyOf(seen);
    }

    /** A closed walk for a proposed edge, or an empty list. */
    public static List<Long> cyclePath(Map<Long, List<Long>> edges, Long blocker, Long blocked) {
        if (blocker.equals(blocked)) return List.of(blocker, blocker);
        Map<Long, Long> parents = new HashMap<>();
        Deque<Long> queue = new ArrayDeque<>();
        parents.put(blocked, null);
        queue.add(blocked);
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            if (current.equals(blocker)) {
                List<Long> path = new ArrayList<>();
                for (Long node = current; node != null; node = parents.get(node)) path.add(node);
                Collections.reverse(path);
                path.add(0, blocker);
                return List.copyOf(path);
            }
            for (Long next : edges.getOrDefault(current, List.of())) {
                if (!parents.containsKey(next)) {
                    parents.put(next, current);
                    queue.addLast(next);
                }
            }
        }
        return List.of();
    }
}
