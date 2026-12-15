package team.sprintory_backend.task.repositories;

import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.dependency.models.TaskDependency;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The query behind a project's task list (story 9). Every given filter narrows the result (AND);
 * {@code q} matches the title or the key. Deleted tasks are left out by {@code Task}'s
 * {@code @SQLRestriction}.
 */
public final class TaskSpecifications {

    private static final char ESCAPE = '\\';

    private TaskSpecifications() {
    }

    public static Specification<Task> matching(Long projectId, TaskSearchFilters filters) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("project").get("id"), projectId));
            predicates.add(cb.isNull(root.get("parent")));
            if (filters.type() != null) {
                predicates.add(cb.equal(root.get("type"), TaskType.valueOf(filters.type())));
            }
            if (filters.priority() != null) {
                predicates.add(cb.equal(root.get("priority"), TaskPriority.valueOf(filters.priority())));
            }
            if (filters.statusId() != null) {
                predicates.add(cb.equal(root.get("status").get("id"), filters.statusId()));
            }
            List<Long> assigneeIds = filters.effectiveAssigneeIds();
            if (!assigneeIds.isEmpty()) {
                // Correlated EXISTS avoids duplicate rows and incorrect pagination/counts.
                Subquery<Integer> parentAssignment = query.subquery(Integer.class);
                Root<Task> assigned = parentAssignment.correlate(root);
                parentAssignment.select(cb.literal(1)).where(assigned.join("assignees").get("id").in(assigneeIds));
                Predicate parentMatches = cb.exists(parentAssignment);
                if (Boolean.TRUE.equals(filters.includeSubtaskAssignees())) {
                    Subquery<Integer> matchingChild = query.subquery(Integer.class);
                    Root<Task> child = matchingChild.from(Task.class);
                    matchingChild.select(cb.literal(1)).where(
                            cb.equal(child.get("parent").get("id"), root.get("id")),
                            cb.equal(child.get("project").get("id"), projectId),
                            cb.isNull(child.get("deletedAt")),
                            child.join("assignees").get("id").in(assigneeIds));
                    predicates.add(cb.or(parentMatches, cb.exists(matchingChild)));
                } else {
                    predicates.add(parentMatches);
                }
            }
            if (filters.sprintId() != null) {
                predicates.add(cb.equal(root.get("sprint").get("id"), filters.sprintId()));
            } else if (Boolean.TRUE.equals(filters.noSprint())) {
                predicates.add(cb.isNull(root.get("sprint")));
            }
            if (filters.milestoneId() != null) {
                predicates.add(cb.equal(root.get("milestone").get("id"), filters.milestoneId()));
            } else if (Boolean.TRUE.equals(filters.noMilestone())) {
                predicates.add(cb.isNull(root.get("milestone")));
            }
            if (Boolean.TRUE.equals(filters.blockedOnly())) {
                Subquery<Integer> open = query.subquery(Integer.class);
                Root<TaskDependency> link = open.from(TaskDependency.class);
                Root<Task> blocker = open.from(Task.class);
                open.select(cb.literal(1)).where(
                    cb.equal(link.get("blockedId"), root.get("id")),
                    cb.equal(link.get("projectId"), projectId),
                    cb.equal(link.get("blockerId"), blocker.get("id")),
                    cb.isNull(blocker.get("deletedAt")),
                    cb.notEqual(blocker.get("status").get("category"), BoardColumnCategory.DONE));
                predicates.add(cb.exists(open));
            }
            if (Boolean.TRUE.equals(filters.overdueOnly())) {
                // The Progress report's overdue count uses the same rule (docs/reports-docs.md §4.4).
                predicates.add(cb.lessThan(root.get("dueDate"), LocalDate.now()));
                predicates.add(cb.notEqual(root.get("status").get("category"), BoardColumnCategory.DONE));
            }
            if (filters.label() != null) {
                // "exists" rather than a join, so a task is listed once whatever its labels.
                Subquery<Integer> labelled = query.subquery(Integer.class);
                Root<Task> task = labelled.correlate(root);
                Join<Task, String> label = task.join("labels");
                labelled.select(cb.literal(1))
                        .where(cb.equal(cb.lower(label), filters.label().toLowerCase(Locale.ROOT)));
                predicates.add(cb.exists(labelled));
            }
            if (filters.q() != null) {
                String pattern = "%" + Pageables.escapeLike(filters.q().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, ESCAPE),
                        cb.like(cb.lower(root.get("key")), pattern, ESCAPE)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}