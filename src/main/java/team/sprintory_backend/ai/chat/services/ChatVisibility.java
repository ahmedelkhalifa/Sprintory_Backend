package team.sprintory_backend.ai.chat.services;

import team.sprintory_backend.project.services.ProjectAccessResult;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Conservative per-turn provenance: an old turn is available only while its user still has every permission
 * they had then. No role names: a new role that only adds permissions must not hide old turns. The workload
 * scope is covered too, because it comes from ALLOCATION_VIEW_ALL and ALLOCATION_VIEW_OWN alone.
 */
public final class ChatVisibility {
    private ChatVisibility() {}
    public static Set<String> snapshot(ProjectAccessResult access) {
        return access.permissions().stream().map(p -> "permission:" + p.name()).collect(Collectors.toUnmodifiableSet());
    }
}
