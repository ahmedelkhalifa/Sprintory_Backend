package team.sprintory_backend.github.models;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import team.sprintory_backend.task.models.Task;

import java.time.Instant;

/**
 * A branch, commit or pull request that mentions a task's key (R28, docs/integrations-docs.md
 * §4.4). One row per (task, type, external id): a repeated event updates it. Written only by
 * the webhook processing, with its own timestamps (no {@code BaseEntity}: no person writes it).
 * Text comes from GitHub and is plain text, never HTML.
 */
@Entity
@Table(name = "github_links")
@Getter
@NoArgsConstructor
public class GitHubLink {

    public static final int TITLE_MAX = 500;
    public static final int AUTHOR_MAX = 255;
    public static final int URL_MAX = 1000;
    public static final int EXTERNAL_ID_MAX = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Task task;

    /** The connection it came through; its {@code disconnectedAt} marks the link "Repository disconnected". */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private GitHubRepositoryConnection connection;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private GitHubLinkType type;

    /** {@code "<repository id>:<branch>"}, the commit SHA, or GitHub's pull request id. */
    @Column(name = "external_id", nullable = false, updatable = false, length = EXTERNAL_ID_MAX)
    private String externalId;

    /** Branch name, first line of the commit message, or pull request title. */
    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    /** GitHub login, or the commit author's name when GitHub gives no login. */
    @Column(length = AUTHOR_MAX)
    private String author;

    @Column(nullable = false, length = URL_MAX)
    private String url;

    /** Pull requests only. */
    @Column(name = "pr_number")
    private Integer prNumber;

    /** Pull requests only. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private PullRequestState state;

    /** Commit time, branch creation, or the pull request's last state change. */
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public GitHubLink(Task task, GitHubRepositoryConnection connection, GitHubLinkType type, String externalId,
                      String title, String author, String url, Integer prNumber, PullRequestState state,
                      Instant occurredAt, Instant now) {
        this.task = task;
        this.connection = connection;
        this.type = type;
        this.externalId = externalId;
        this.prNumber = prNumber;
        update(title, author, url, state, occurredAt, now);
    }

    /** A later event about the same item: its current title, state and time. */
    public void update(String title, String author, String url, PullRequestState state,
                       Instant occurredAt, Instant now) {
        this.title = title;
        this.author = author;
        this.url = url;
        this.state = state;
        this.occurredAt = occurredAt;
        this.updatedAt = now;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GitHubLink other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
