package team.sprintory_backend.ai.chat.services;

import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.allocation.services.WorkloadService;

import java.util.Set;
import java.util.TreeSet;

/** Conservative per-turn provenance: an old turn is available only while its full read scope remains. */
public final class ChatVisibility {
    private ChatVisibility() {}
    public static Set<String> snapshot(ProjectAccessResult access) {
        Set<String> scope = new TreeSet<>();
        access.permissions().forEach(p -> scope.add("permission:" + p.name()));
        access.projectMember().getRoles().forEach(r -> scope.add("role:" + r.name()));
        var workload = WorkloadService.scope(access);
        if (workload != null) scope.add("workload:" + workload.name());
        return Set.copyOf(scope);
    }
}
