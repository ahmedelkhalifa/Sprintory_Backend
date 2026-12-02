package team.sprintory_backend.jiraimport.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.user.models.User;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Explicit, project-scoped repair for legacy imports; never runs on startup or normal import. */
@Service
@RequiredArgsConstructor
public class JiraFormatRepairService {
    private final JiraCsvReader csvReader;
    private final JiraDescriptionConverter converter;
    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final EntityManager em;
    private final ObjectMapper mapper;
    @Value("${sprintory.jira-format-repair.enabled:false}") private boolean enabled;

    public record Finding(String jiraKey, String kind, Long id, String status) {}
    public record Report(String planToken, int eligible, int updated, List<Finding> findings) {}
    private record Change(String kind, long id, String before, String after) {}
    private record Plan(Report report, List<Change> changes) {}

    private void permitted(User actor, Long projectId) {
        if (!enabled) throw new AccessDeniedException("Jira format repair is disabled on this server.");
        var permissions = access.requireActive(projectId, actor, ProjectPermission.EDIT_SETTINGS);
        if (permissions.project().getLifecycleStatus() != ProjectLifecycleState.ACTIVE
                || permissions.project().getTemplate() != ProjectTemplate.SCRUM) {
            throw new BadRequestException("Only active imported Scrum projects can be repaired.");
        }
        if (!permissions.can(ProjectPermission.EDIT_TASKS) || !permissions.can(ProjectPermission.CONFIGURE_BOARD)
                || !permissions.can(ProjectPermission.VIEW_WORK)) {
            throw new AccessDeniedException("Project Manager permissions are required for Jira format repair.");
        }
    }
    @Transactional(readOnly = true)
    public Report preview(User actor, Long projectId, byte[] csv) {
        permitted(actor, projectId);
        return plan(projectId, csv).report;
    }
    @Transactional
    public Report execute(User actor, Long projectId, byte[] csv, String token, String confirmation) {
        permitted(actor, projectId);
        if (!"REPAIR".equals(confirmation)) throw new BadRequestException("Type REPAIR to confirm the operation.");
        var project = projects.lockById(projectId).orElseThrow(() -> new BadRequestException("Project no longer exists."));
        em.refresh(project);
        permitted(actor, projectId);
        Plan plan = plan(projectId, csv);
        if (token == null || !token.equals(plan.report.planToken)) {
            throw new BadRequestException("The repair plan changed. Preview the same CSV again before applying.");
        }
        // CAS protects the exact values previewed; a concurrent edit aborts the entire repair.
        for (Change c : plan.changes) {
            String sql = c.kind.equals("description") ? """
                    update tasks t set description = :after
                    where t.id = :id and t.project_id = :project and t.deleted_at is null and t.description = :before
                    and not exists (select 1 from task_history h where h.task_id = t.id and h.field = 'DESCRIPTION')
                    """ : """
                    update task_comments c set body = :after
                    where c.id = :id and c.deleted_at is null and c.edited_at is null and c.body = :before
                    and exists (select 1 from tasks t where t.id = c.task_id and t.project_id = :project and t.deleted_at is null)
                    """;
            int changed = em.createNativeQuery(sql).setParameter("after", c.after).setParameter("id", c.id)
                    .setParameter("project", projectId).setParameter("before", c.before).executeUpdate();
            if (changed != 1) throw new BadRequestException("A repair target changed. No changes were committed; preview again.");
        }
        // Deliberately do not emit user edits, mention notifications, or modify original author/timestamps.
        return new Report(plan.report.planToken, plan.report.eligible, plan.changes.size(), plan.report.findings);
    }

    @SuppressWarnings("unchecked")
    private Plan plan(Long projectId, byte[] csv) {
        var parsed = csvReader.parse(csv);
        Map<String, JiraCsvReader.Issue> sources = new TreeMap<>(); Set<String> keys = new HashSet<>();
        for (var issue : parsed.issues()) {
            if (sources.putIfAbsent(issue.issueId(), issue) != null || !keys.add(issue.key()))
                throw new BadRequestException("Duplicate Jira issue identity in repair CSV.");
        }
        List<Object[]> rows = em.createNativeQuery("""
                select j.jira_issue_id, j.jira_key, t.id, t.description, t.deleted_at is not null,
                  exists (select 1 from task_history h where h.task_id = t.id and h.field = 'DESCRIPTION')
                from jira_imported_issues j join tasks t on t.id = j.task_id
                where j.project_id = :project and t.project_id = :project order by j.jira_issue_id
                """).setParameter("project", projectId).getResultList();
        List<Object[]> commentRows = em.createNativeQuery("""
                select c.task_id, c.id, c.body, c.edited_at is not null, c.deleted_at is not null
                from task_comments c join jira_imported_issues j on j.task_id = c.task_id
                where j.project_id = :project order by c.task_id, c.id
                """).setParameter("project", projectId).getResultList();
        Map<Long, List<Object[]>> comments = new HashMap<>();
        for (Object[] row : commentRows) comments.computeIfAbsent(((Number)row[0]).longValue(), ignored -> new ArrayList<>()).add(row);
        List<Finding> findings = new ArrayList<>(); List<Change> changes = new ArrayList<>();
        Set<String> matched = new HashSet<>();
        for (Object[] row : rows) {
            String sourceId = (String) row[0], key = (String) row[1]; long id = ((Number)row[2]).longValue();
            var issue = sources.get(sourceId);
            if (issue == null || !key.equals(issue.key())) { findings.add(new Finding(key, "task", id, "SOURCE_MISSING_OR_KEY_MISMATCH")); continue; }
            matched.add(sourceId);
            if (Boolean.TRUE.equals(row[4])) { findings.add(new Finding(key, "task", id, "DELETED_TASK")); continue; }
            String before = converter.legacy(issue.description()), after = converter.convert(issue.description());
            String stored = (String) row[3];
            String status = Objects.equals(stored, after)
                    ? (Objects.equals(before, after) ? "NO_FORMAT_CHANGE" : "ALREADY_FORMATTED")
                    : Boolean.TRUE.equals(row[5]) || !Objects.equals(stored, before) ? "EDITED_OR_SOURCE_DIFFERS" : "ELIGIBLE";
            findings.add(new Finding(key, "description", id, status));
            if (status.equals("ELIGIBLE")) changes.add(new Change("description", id, before, after));

            // Legacy imports have no per-comment provenance. Require exactly one original and one
            // unambiguous exact stored body (including the import author/date prefix); skip duplicates.
            Map<String, List<String>> originals = new LinkedHashMap<>();
            for (String raw : issue.comments()) originals.computeIfAbsent(converter.legacyComment(raw), ignored -> new ArrayList<>()).add(raw);
            // A stored body may be the converted text of one source and the legacy text of
            // another. Count all candidate associations first; never choose one arbitrarily.
            Map<String, String> converted = new LinkedHashMap<>();
            Map<Long, Integer> associations = new HashMap<>();
            for (var entry : originals.entrySet()) {
                String next = converter.convertComment(entry.getValue().get(0));
                converted.put(entry.getKey(), next);
                for (Object[] c : comments.getOrDefault(id, List.of())) {
                    if (Objects.equals(c[2], entry.getKey()) || Objects.equals(c[2], next))
                        associations.merge(((Number)c[1]).longValue(), 1, Integer::sum);
                }
            }
            for (var entry : originals.entrySet()) {
                String old = entry.getKey(); String next = converted.get(old);
                List<Object[]> matching = comments.getOrDefault(id, List.of()).stream()
                        .filter(c -> Objects.equals(c[2], old) || Objects.equals(c[2], next)).toList();
                if (entry.getValue().size() != 1 || matching.size() != 1) {
                    findings.add(new Finding(key, "comment", null, matching.isEmpty() ? "COMMENT_NOT_FOUND_OR_EDITED" : "AMBIGUOUS_COMMENT")); continue;
                }
                Object[] c = matching.get(0); long cid = ((Number)c[1]).longValue();
                String cs = associations.getOrDefault(cid, 0) != 1 ? "AMBIGUOUS_COMMENT" : Boolean.TRUE.equals(c[3]) || Boolean.TRUE.equals(c[4])
                        ? "EDITED_OR_DELETED_COMMENT" : Objects.equals(old, next) ? "NO_FORMAT_CHANGE"
                        : Objects.equals(c[2], next) ? "ALREADY_FORMATTED" : "ELIGIBLE";
                findings.add(new Finding(key, "comment", cid, cs));
                if (cs.equals("ELIGIBLE")) changes.add(new Change("comment", cid, old, next));
            }
        }
        for (var issue : sources.values()) if (!matched.contains(issue.issueId()))
            findings.add(new Finding(issue.key(), "task", null, "NO_MATCHING_IMPORT_PROVENANCE"));
        // Guard against even a different CSV producing a coincidentally identical candidate list.
        String token = hash(mapper.writeValueAsString(List.of(projectId, hash(csv), findings, changes.stream()
                .map(c -> List.of(c.kind, c.id, hash(c.before.getBytes(StandardCharsets.UTF_8)), hash(c.after.getBytes(StandardCharsets.UTF_8))))
                .toList())).getBytes(StandardCharsets.UTF_8));
        return new Plan(new Report(token, changes.size(), 0, List.copyOf(findings)), List.copyOf(changes));
    }
    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
