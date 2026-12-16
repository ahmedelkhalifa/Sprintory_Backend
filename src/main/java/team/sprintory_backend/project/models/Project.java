package team.sprintory_backend.project.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import team.sprintory_backend.audit.BaseEntity;
import team.sprintory_backend.workspace.models.Workspace;

import java.time.Instant;

/**
 * A project inside a workspace (R02). Story 6 adds the Scrum/Kanban template, because the
 * roles a project offers depend on it; story 8 (R06) adds the key and the board
 * ({@link ProjectBoard}).
 */
@Entity
@Table(name = "projects",
        uniqueConstraints = @UniqueConstraint(columnNames = {"workspace_id", "project_key"}))
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Project extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Workspace workspace;

    @Column(nullable = false, length = 100)
    private String name;

    /**
     * Upper-case, unique within the workspace, never changes: task keys (story 9) are built from
     * it. The column is {@code project_key} because {@code key} is an SQL keyword.
     */
    @Column(name = "project_key", nullable = false, updatable = false, length = 10)
    private String key;

    /** Optional, no length limit; null when not set. */
    @Column(columnDefinition = "text")
    private String description;

    /** Chosen at creation; never changes. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ProjectTemplate template;

    /** A charter becomes read-only when the project is completed or archived (PMP-63). */
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'ACTIVE'")
    @Column(name = "lifecycle_status", nullable = false, length = 20)
    private ProjectLifecycleState lifecycleStatus = ProjectLifecycleState.ACTIVE;

    /**
     * When the project stopped being {@code ACTIVE}; null while it is. The workload history
     * (PMP-55) counts this project's allocations only before that day. Whoever changes
     * {@link #lifecycleStatus} (PMP-63) keeps it right: set it on leaving {@code ACTIVE}, keep it
     * on {@code COMPLETED → ARCHIVED}, clear it on reopen or restore to {@code ACTIVE}
     * (docs/reports-docs.md §8).
     */
    @Column(name = "closed_at")
    private Instant closedAt;

    /** State to which an archived project is restored. */
    @Enumerated(EnumType.STRING)
    @Column(name = "archived_from", length = 20)
    private ProjectLifecycleState archivedFrom;

    @Column(name = "archive_reason", length = 1000)
    private String archiveReason;

    @Column(name = "archived_at")
    private Instant archivedAt;

    /** Project default sprint length; 14 days until the settings UI supports editing it. */
    @Builder.Default
    @ColumnDefault("14")
    @Column(name = "sprint_length_days", nullable = false)
    private int sprintLengthDays = 14;

    /**
     * Whether a merged GitHub pull request moves its linked tasks to Done (R28,
     * docs/integrations-docs.md §4.5). On by default; switched by the Project Manager.
     */
    @Builder.Default
    @ColumnDefault("true")
    @Column(name = "github_auto_move", nullable = false)
    private boolean githubAutoMove = true;

    /**
     * Whether a pushed commit is also linked to the tasks named in its branch, not only to the keys
     * in its message (R28, docs/integrations-docs.md §4.3). Off by default; switched by the Project Manager.
     */
    @Builder.Default
    @ColumnDefault("false")
    @Column(name = "github_branch_commits", nullable = false)
    private boolean githubBranchCommits = false;

    /**
     * The number of the project's latest task, so the next one is {@code KEY-(n+1)} (story 9).
     * Never decreases, so task keys are never reused. Only {@code ProjectRepository
     * .incrementTaskNumber} changes it: {@code updatable = false} keeps a save of this entity from
     * writing back a stale value.
     */
    @Column(name = "last_task_number", nullable = false, updatable = false)
    private int lastTaskNumber;

    /**
     * The logo's key in the attachment storage, null when none (docs/images-docs.md). Changed
     * only by {@code ProjectRepository.setLogoKey}, for the same reason as above.
     */
    @Column(name = "logo_key", updatable = false, length = 36)
    private String logoKey;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Project other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}