package team.sprintory_backend.allocation.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.allocation.dto.AllocationScope;
import team.sprintory_backend.allocation.dto.WorkloadResponse;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Bucket;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Level;
import team.sprintory_backend.allocation.dto.WorkloadResponse.OwnPeak;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Person;
import team.sprintory_backend.allocation.dto.WorkloadResponse.PersonPeak;
import team.sprintory_backend.allocation.dto.WorkloadResponse.Warning;
import team.sprintory_backend.allocation.repositories.AllocationRepository;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** PMP-53 read-only projection of PMP-52. Two bulk data queries, no per-person repository calls. */
@Service
@RequiredArgsConstructor
public class WorkloadService {
    private final AllocationRepository allocations;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final ProjectAccess access;

    private record Range(String granularity, LocalDate from, LocalDate to) {
        boolean weekly() { return granularity.equals("week"); }
    }
    private record Shares(List<AllocationLoad.Span> here, List<AllocationLoad.Span> other) {
        Shares() { this(new ArrayList<>(), new ArrayList<>()); }
    }
    private record PersonDays(User user, List<AllocationLoad.Peak> days) {}

    /**
     * Separate from PMP-52 scope: workspace administration alone never grants workload access.
     * The workload history report (PMP-55) uses the same rule.
     */
    public static AllocationScope scope(ProjectAccessResult checked) {
        if (checked.projectMember() == null) return null;
        Set<ProjectPermission> permissions = ProjectRole.permissionsOf(checked.projectMember().getRoles());
        if (permissions.contains(ProjectPermission.ALLOCATION_VIEW_ALL)) return AllocationScope.ALL;
        if (permissions.contains(ProjectPermission.ALLOCATION_VIEW_OWN)) return AllocationScope.OWN;
        return null;
    }

    @Transactional(readOnly = true)
    public WorkloadResponse workload(User actor, Long projectId, String granularity, LocalDate from, LocalDate to) {
        ProjectAccessResult checked = access.requireVisible(projectId, actor);
        if (checked.projectMember() == null) throw new ResourceNotFoundException("Project not found.");
        AllocationScope scope = scope(checked);
        if (scope == null) throw new AccessDeniedException("Project permission required: ALLOCATION_VIEW_OWN");
        LocalDate today = LocalDate.now();
        Range range = range(granularity, from, to, today);
        List<User> people = people(checked, actor, scope);
        List<PersonDays> data = days(checked, people, range.from(), range.to());
        Map<Long, Long> counts = new HashMap<>();
        if (!people.isEmpty()) {
            for (Object[] row : tasks.countOpenAssignedTopLevel(projectId, ids(people), BoardColumnCategory.DONE)) {
                counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }
        List<Person> result = new ArrayList<>();
        List<Warning> warnings = new ArrayList<>();
        for (PersonDays person : data) {
            Long id = person.user().getId();
            result.add(new Person(id, AuditTarget.displayName(person.user()), counts.getOrDefault(id, 0L),
                    AllocationLoad.buckets(person.days(), range.weekly())));
            warnings.addAll(AllocationLoad.warnings(id, person.days()));
        }
        result.sort(Comparator.comparingInt(WorkloadService::peak).reversed()
                .thenComparing(Person::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Person::userId));
        warnings.sort(Comparator.comparing(Warning::from).thenComparing(Warning::userId));
        return new WorkloadResponse(scope, canManage(checked), today, range.granularity(), range.from(), range.to(),
                List.copyOf(result), List.copyOf(warnings));
    }

    /**
     * Extra fields for the existing capacity endpoint. Null means no workload permission.
     * The project health card (PMP-57) reads {@code overallocatedCount}, so both show the same number.
     */
    public record Card(AllocationScope scope, Integer overallocatedCount, List<PersonPeak> topLoadedThisWeek, OwnPeak myPeak) {
        static Card hidden() { return new Card(null, null, null, null); }
    }

    public Card card(ProjectAccessResult checked, User actor, LocalDate today) {
        AllocationScope scope = scope(checked);
        if (scope == null) return Card.hidden();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        LocalDate end = today.plusDays(55);
        List<PersonDays> data = days(checked, people(checked, actor, scope), monday, end);
        if (scope == AllocationScope.OWN) {
            int peak = data.stream().flatMap(person -> person.days().stream())
                    .filter(day -> !day.date().isBefore(today)).mapToInt(AllocationLoad.Peak::total).max().orElse(0);
            return new Card(scope, null, null, new OwnPeak(peak, Level.of(peak)));
        }
        int count = 0;
        List<PersonPeak> top = new ArrayList<>();
        for (PersonDays person : data) {
            if (person.days().stream().anyMatch(day -> !day.date().isBefore(today)
                    && Level.of(day.total()) == Level.OVERALLOCATED)) count++;
            int peak = person.days().stream().filter(day -> !day.date().isAfter(monday.plusDays(6)))
                    .mapToInt(AllocationLoad.Peak::total).max().orElse(0);
            top.add(new PersonPeak(person.user().getId(), AuditTarget.displayName(person.user()), peak, Level.of(peak)));
        }
        top.sort(Comparator.comparingInt(PersonPeak::total).reversed()
                .thenComparing(PersonPeak::name, String.CASE_INSENSITIVE_ORDER).thenComparing(PersonPeak::userId));
        return new Card(scope, count, top.stream().limit(3).toList(), null);
    }

    private static boolean canManage(ProjectAccessResult checked) {
        return checked.can(ProjectPermission.ALLOCATION_MANAGE)
                && !checked.workspaceMember().getWorkspace().isArchived()
                && checked.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
    }

    private List<User> people(ProjectAccessResult checked, User actor, AllocationScope scope) {
        if (scope == AllocationScope.OWN) return List.of(actor);
        return members.findAllWithUserAndRolesByProjectId(checked.project().getId()).stream()
                .filter(member -> ProjectRole.permissionsOf(member.getRoles()).contains(ProjectPermission.ALLOCATION_VIEW_OWN))
                .map(ProjectMember::getUser).toList();
    }

    private static List<Long> ids(List<User> people) { return people.stream().map(User::getId).toList(); }

    private List<PersonDays> days(ProjectAccessResult checked, List<User> people, LocalDate from, LocalDate to) {
        if (people.isEmpty()) return List.of();
        Map<Long, Shares> byUser = spans(checked, people, from, to);
        return people.stream().map(user -> {
            Shares shares = byUser.getOrDefault(user.getId(), new Shares());
            return new PersonDays(user, AllocationLoad.daily(shares.here(), shares.other(), from, to));
        }).toList();
    }

    /** Caller-scoped allocation spans for the risk engine; the same query and arithmetic as workload. */
    public record PersonSpans(long id, String name, List<AllocationLoad.Span> here, List<AllocationLoad.Span> other) {
        public PersonSpans { here = List.copyOf(here); other = List.copyOf(other); }
    }

    public List<PersonSpans> riskPeople(
            ProjectAccessResult checked, User actor, LocalDate from, LocalDate to) {
        if (scope(checked) != AllocationScope.ALL) return List.of();
        List<User> people = people(checked, actor, AllocationScope.ALL);
        Map<Long, Shares> byUser = spans(checked, people, from, to);
        return people.stream().sorted(Comparator.comparing(User::getId)).map(user -> {
            Shares shares = byUser.getOrDefault(user.getId(), new Shares());
            return new PersonSpans(user.getId(),
                    AuditTarget.displayName(user), shares.here(), shares.other());
        }).toList();
    }

    private Map<Long, Shares> spans(ProjectAccessResult checked, List<User> people, LocalDate from, LocalDate to) {
        if (people.isEmpty()) return Map.of();
        Long projectId = checked.project().getId();
        Map<Long, Shares> byUser = new HashMap<>();
        for (Object[] row : allocations.findWorkloadSpans(checked.project().getWorkspace().getId(), ids(people),
                ProjectLifecycleState.ACTIVE, ProjectRole.VIEWER, from, to)) {
            Shares shares = byUser.computeIfAbsent(((Number) row[0]).longValue(), ignored -> new Shares());
            AllocationLoad.Span span = new AllocationLoad.Span((LocalDate) row[2], (LocalDate) row[3], ((Number) row[4]).intValue());
            (projectId.equals(((Number) row[1]).longValue()) ? shares.here() : shares.other()).add(span);
        }
        return byUser;
    }

    private static int peak(Person person) {
        return person.buckets().stream().mapToInt(Bucket::total).max().orElse(0);
    }

    private static Range range(String granularity, LocalDate from, LocalDate to, LocalDate today) {
        String mode = granularity == null ? "week" : granularity;
        if (!mode.equals("week") && !mode.equals("day")) throw new BadRequestException("Granularity must be week or day.");
        boolean weekly = mode.equals("week");
        if (from == null && to == null) {
            from = weekly ? today.with(DayOfWeek.MONDAY) : today;
            to = from.plusDays(weekly ? 55 : 27);
        } else if (from == null || to == null) {
            throw new BadRequestException("Provide both from and to, or neither.");
        }
        if (from.getYear() < 1 || to.getYear() > 9999 || to.isBefore(from)) {
            throw new BadRequestException("Invalid workload date range.");
        }
        long length = ChronoUnit.DAYS.between(from, to) + 1;
        long weeks = ChronoUnit.WEEKS.between(from.with(DayOfWeek.MONDAY), to.with(DayOfWeek.MONDAY)) + 1;
        if (weekly ? weeks > 26 : length > 62) {
            throw new BadRequestException(weekly ? "Weekly workload range cannot exceed 26 weeks." : "Daily workload range cannot exceed 62 days.");
        }
        return new Range(mode, from, to);
    }
}
