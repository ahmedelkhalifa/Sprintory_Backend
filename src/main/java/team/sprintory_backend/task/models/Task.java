package team.sprintory_backend.task.models;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.JoinTable;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.annotations.SQLRestriction;
import team.sprintory_backend.audit.BaseEntity;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.user.models.User;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * A task inside a project (R09). Deleting is a soft delete: {@code deletedAt} is set and the
 * {@link SQLRestriction} hides the row from every JPA read. Native SQL must filter
 * {@code deleted_at is null} itself.
 */
@Entity
@Table(name = "tasks",
        uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "task_number"}))
@SQLRestriction("deleted_at is null")
// An unrelated edit must not write stale dates back over a concurrent scheduling edit.
@DynamicUpdate
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Task extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Project project;

    /** Per-project sequence number, from {@code Project.lastTaskNumber}; never reused. */
    @Column(name = "task_number", nullable = false, updatable = false)
    private int number;

    /** Project key + number, e.g. {@code MOB-42}. Stored so it can be searched. */
    @Column(name = "task_key", nullable = false, updatable = false, length = 21)
    private String key;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority;

    /**
     * The board column the task is in. No cascade on purpose: removing a column must never
     * delete tasks silently. Deleting the whole project still works, see V6.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "status_column_id", nullable = false)
    private ProjectBoardColumn status;

    /** Equal assignees. The database also enforces same-project membership. */
    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "task_assignees", joinColumns = @JoinColumn(name = "task_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @BatchSize(size = 100)
    private Set<User> assignees = new HashSet<>();

    /** Stable compatibility projection for legacy callers; not a primary assignee. */
    public User getAssignee() {
        return orderedAssignees().stream().findFirst().orElse(null);
    }

    public java.util.List<User> orderedAssignees() {
        return assignees.stream().sorted(java.util.Comparator.comparing(User::getId)).toList();
    }

    /** Compatibility for legacy single-person callers (Jira import and older fixtures). */
    public void setAssignee(User user) {
        assignees.clear();
        if (user != null) assignees.add(user);
    }

    public static class TaskBuilder {
        public TaskBuilder assignee(User user) {
            return assignees(user == null ? new HashSet<>() : new HashSet<>(Set.of(user)));
        }
    }

    /** Story points, 0 or more; null when not estimated. */
    private Integer estimate;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    /** Order inside the status column; lower comes first. Internal, never sent to clients. */
    @Column(name = "board_position", nullable = false)
    private long boardPosition;

    /** Order in the product backlog (Scrum); lower comes first. Internal, never sent to clients. */
    @Column(name = "backlog_rank", nullable = false)
    private long backlogRank;

    /** Parent sprint assignment; subtasks inherit this from their parent. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sprint_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Sprint sprint;

    @Column(name = "sprint_position")
    private Long sprintPosition;

    /**
     * At most one milestone (R12); top-level tasks only, subtasks show their parent's. Deleting the
     * milestone clears it on every task, deleted ones included.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "milestone_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Milestone milestone;

    /** "Carried over ×N": how many ended sprints this task left unfinished (PMP-41). Parents only. */
    @Builder.Default
    @ColumnDefault("0")
    @Column(name = "carry_over_count", nullable = false)
    private int carryOverCount = 0;

    /** Free-text tags; batch-loaded so a page of tasks does not run one query per row. */
    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "task_labels", joinColumns = @JoinColumn(name = "task_id", nullable = false))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @Column(name = "label", nullable = false, length = 50)
    @BatchSize(size = 100)
    private Set<String> labels = new HashSet<>();

    /** Null for a top-level task; a subtask cannot become a parent. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_task_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Task parent;

    /** Time estimate for subtasks only, in minutes. Parent tasks use story points. */
    @Column(name = "estimate_minutes")
    private Integer estimateMinutes;

    /** Parent id if the child was deleted by parent cascade; never set on manual child delete. */
    @Column(name = "deleted_with_parent_id")
    private Long deletedWithParentId;

    /** Closed without delivery by project completion; cleared when the project reopens. */
    @Column(name = "closed_as_wont_do", nullable = false)
    private boolean closedAsWontDo;

    /** Set when the task is deleted; the row stays in the database. */
    private Instant deletedAt;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Task other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}