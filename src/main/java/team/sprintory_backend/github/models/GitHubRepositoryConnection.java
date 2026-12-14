package team.sprintory_backend.github.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import team.sprintory_backend.audit.BaseEntity;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.user.models.User;

import java.time.Instant;

/**
 * A GitHub repository connected to a project (R28, docs/integrations-docs.md §3). Disconnecting
 * only sets {@link #disconnectedAt}: the row stays, so links made through it can show
 * "Repository disconnected". One active connection per (project, repository).
 */
@Entity
@Table(name = "github_repository_connections")
@Getter
@NoArgsConstructor
public class GitHubRepositoryConnection extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Project project;

    /** GitHub's numeric id: stays the same when the repository is renamed or moved. */
    @Column(name = "github_repository_id", nullable = false, updatable = false)
    private Long githubRepositoryId;

    @Column(name = "installation_id", nullable = false, updatable = false)
    private Long installationId;

    /** {@code owner/name} when it was connected. */
    @Column(name = "full_name", nullable = false, updatable = false, length = 200)
    private String fullName;

    /** Null once that account is deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connected_by_id", updatable = false)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User connectedBy;

    @Column(name = "connected_at", nullable = false, updatable = false)
    private Instant connectedAt;

    /** Set on disconnect; new events then no longer reach this project through it. */
    @Column(name = "disconnected_at")
    private Instant disconnectedAt;

    public GitHubRepositoryConnection(Project project, Long githubRepositoryId, Long installationId,
                                      String fullName, User connectedBy, Instant connectedAt) {
        this.project = project;
        this.githubRepositoryId = githubRepositoryId;
        this.installationId = installationId;
        this.fullName = fullName;
        this.connectedBy = connectedBy;
        this.connectedAt = connectedAt;
    }

    public boolean isDisconnected() {
        return disconnectedAt != null;
    }

    public void disconnect(Instant now) {
        disconnectedAt = now;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GitHubRepositoryConnection other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
