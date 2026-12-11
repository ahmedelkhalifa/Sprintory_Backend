package team.sprintory_backend.calendar.models;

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

/**
 * A private iCal feed (R28, docs/integrations-docs.md §5): the personal one when {@link #project}
 * is null, otherwise the owner's feed of that project. Only the SHA-256 hash of the token is
 * stored ({@code OpaqueTokens}); regenerating replaces it, so the old URL stops working.
 */
@Entity
@Table(name = "calendar_feeds")
@Getter
@NoArgsConstructor
public class CalendarFeed extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Null for the personal feed. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Project project;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    public CalendarFeed(User user, Project project, String tokenHash) {
        this.user = user;
        this.project = project;
        this.tokenHash = tokenHash;
    }

    /** Regenerate: the new token's hash replaces the old one. */
    public void replaceToken(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CalendarFeed other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
