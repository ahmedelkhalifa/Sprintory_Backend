package team.sprintory_backend.report.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.allocation.services.AllocationLoad;
import team.sprintory_backend.allocation.services.WorkloadService;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse;
import team.sprintory_backend.report.dto.WorkloadHistoryResponse.Person;
import team.sprintory_backend.report.services.WorkloadHistoryCalculator.Range;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Workload history report (PMP-55, docs/reports-docs.md §6). Read-only; PMP-56 exports call it too. */
@Service
@RequiredArgsConstructor
public class WorkloadHistoryService {
    private final ProjectAccess access;
    private final ProjectMemberRepository members;
    private final AllocationRepository allocations;
    private final UserRepository users;

    /** One row of the report: who, and whether they are still in the project. */
    private record Row(User user, boolean currentMember) {
    }

    /** One snapshot for the access check and every number, like the other reports. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public WorkloadHistoryResponse history(User actor, Long projectId, LocalDate from, LocalDate to) {
        ProjectAccessResult checked = access.requireVisible(projectId, actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        AllocationScope scope = WorkloadService.scope(checked);
        if (scope == null) throw new AccessDeniedException("Project permission required: ALLOCATION_VIEW_OWN");
        LocalDate today = LocalDate.now();
        Range range = WorkloadHistoryCalculator.range(from, to, today);

        List<Row> rows = scope == AllocationScope.OWN ? List.of(new Row(actor, true)) : everyone(projectId, range);
        Map<Long, List<AllocationLoad.Span>> here = new HashMap<>();
        Map<Long, List<AllocationLoad.Span>> others = new HashMap<>();
        List<Long> ids = rows.stream().map(row -> row.user().getId()).toList();
        for (Object[] r : allocations.findHistorySpans(checked.project().getWorkspace().getId(), ids,
                range.from(), range.to())) {
            AllocationLoad.Span span = WorkloadHistoryCalculator.clip(
                    new AllocationLoad.Span((LocalDate) r[2], (LocalDate) r[3], ((Number) r[4]).intValue()),
                    (ProjectLifecycleState) r[5], (Instant) r[6]);
            if (span == null) continue;
            Long userId = ((Number) r[0]).longValue();
            (projectId.equals(((Number) r[1]).longValue()) ? here : others)
                    .computeIfAbsent(userId, ignored -> new ArrayList<>()).add(span);
        }

        List<Person> people = new ArrayList<>();
        for (Row row : rows) {
            Long id = row.user().getId();
            people.add(WorkloadHistoryCalculator.person(id, AuditTarget.displayName(row.user()), row.currentMember(),
                    here.getOrDefault(id, List.of()), others.getOrDefault(id, List.of()), range));
        }
        Integer overallocatedPeople = scope == AllocationScope.OWN ? null
                : (int) people.stream().filter(person -> person.overallocatedWeeks() > 0).count();
        return new WorkloadHistoryResponse(scope, today, range.from(), range.to(), overallocatedPeople,
                WorkloadHistoryCalculator.sort(people));
    }

    /**
     * Current members who can be allocated (as on the Workload page), plus everyone who had a
     * project allocation here during the range and has left the project since (AC 29).
     */
    private List<Row> everyone(Long projectId, Range range) {
        List<ProjectMember> current = members.findAllWithUserAndRolesByProjectId(projectId);
        List<Row> rows = new ArrayList<>();
        Set<Long> currentIds = new HashSet<>();
        for (ProjectMember member : current) {
            currentIds.add(member.getUser().getId());
            if (ProjectRole.permissionsOf(member.getRoles()).contains(ProjectPermission.ALLOCATION_VIEW_OWN)) {
                rows.add(new Row(member.getUser(), true));
            }
        }
        List<Long> former = allocations.findAllocatedUserIds(projectId, range.from(), range.to()).stream()
                .filter(id -> !currentIds.contains(id)).toList();
        if (!former.isEmpty()) users.findAllById(former).forEach(user -> rows.add(new Row(user, false)));
        return rows;
    }
}
