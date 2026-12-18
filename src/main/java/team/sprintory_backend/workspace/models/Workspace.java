package team.sprintory_backend.workspace.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import team.sprintory_backend.audit.BaseEntity;

import java.time.Instant;

/** Top-level container for an organization's teams and projects (R02). */
@Entity
@Table(name = "workspaces")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Workspace extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    /** Generated from the name at creation and never changed, so links stay stable. */
    @Column(nullable = false, unique = true, updatable = false, length = 100)
    private String slug;

    /** Null while active. An archived workspace is read-only until an admin restores it. */
    private Instant archivedAt;

    /**
     * The logo's key in the attachment storage, null when none (docs/images-docs.md). Changed
     * only by {@code WorkspaceRepository.setLogoKey}: {@code updatable = false} keeps a save of
     * this entity (a rename, an archive) from writing back a stale key.
     */
    @Column(name = "logo_key", updatable = false, length = 36)
    private String logoKey;

    /** The assistant is on (docs/ai-docs.md §11.8); workspace admins can turn it off. */
    @Builder.Default
    @Column(name = "ai_enabled", nullable = false)
    private boolean aiEnabled = true;

    /** The workspace's own lowered monthly token limit; null means the server's workspace maximum. */
    @Column(name = "ai_monthly_token_limit")
    private Long aiMonthlyTokenLimit;

    public boolean isArchived() {
        return archivedAt != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Workspace other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}