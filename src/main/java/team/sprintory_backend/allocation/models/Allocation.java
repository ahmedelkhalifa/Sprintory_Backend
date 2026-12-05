package team.sprintory_backend.allocation.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.annotations.SQLRestriction;
import team.sprintory_backend.audit.BaseEntity;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A person's planned share of their full working time for a project, or for a task inside it,
 * over a period (R20, docs/allocations-docs.md). A task allocation is a breakdown of the
 * person's project allocation, never added on top of it. Deleting is a soft delete: the
 * {@link SQLRestriction} hides deleted rows from every JPA read.
 */
@Entity
@Table(name = "allocations")
@SQLRestriction("deleted_at is null")
@Getter
@Setter
@NoArgsConstructor
public class Allocation extends BaseEntity {

    public static final int NOTE_MAX = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The project's workspace, stored for the cross-project total. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Workspace workspace;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Project project;

    /** The allocated person; never changes. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Null for a project allocation; a top-level task otherwise. Never changes. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id", updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Task task;

    /**
     * The same {@code task_id} column, read-only, for queries only. A join-fetched {@code task}
     * hides a deleted task ({@code @SQLRestriction} on Task), so {@code a.task is null} would be
     * true for it; {@code a.taskId} always tests the column (AllocationRepository.LIVE_TASK).
     * Null in memory until reloaded; code uses {@link #getTask()}.
     */
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "task_id", insertable = false, updatable = false)
    private Long taskId;

    /** Share of full working time, 1–100 ({@code ck_allocations_percent}). */
    @Column(nullable = false)
    private Integer percent;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Null = until further notice; otherwise on or after the start date. */
    @Column(name = "end_date")
    private LocalDate endDate;

    /** Plain text, never rendered as HTML; null when none. */
    @Column(length = NOTE_MAX)
    private String note;

    /** Set when the allocation is deleted. */
    private Instant deletedAt;

    public Allocation(Project project, User user, Task task, Integer percent,
                      LocalDate startDate, LocalDate endDate, String note) {
        this.workspace = project.getWorkspace();
        this.project = project;
        this.user = user;
        this.task = task;
        this.percent = percent;
        this.startDate = startDate;
        this.endDate = endDate;
        this.note = note;
    }

    public boolean isTaskAllocation() {
        return task != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Allocation other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
