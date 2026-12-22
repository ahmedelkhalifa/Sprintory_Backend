package team.sprintory_backend.ai.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * The latest AI order of a project's open tasks (docs/ai-docs.md §12.12), reused while {@link #fingerprint}
 * matches the facts. {@code userId} is null for the whole project, else the member's own tasks.
 */
@Entity
@Table(name = "ai_priority_orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PriorityOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private Long projectId;

    @Column(name = "user_id", updatable = false)
    private Long userId;

    @Column(nullable = false, length = 64)
    private String fingerprint;

    /** The model's choices as JSON ({@code PriorityOrderModel.Choice}). */
    @Column(nullable = false, columnDefinition = "text")
    private String items;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public PriorityOrder(Long projectId, Long userId) {
        this.projectId = projectId;
        this.userId = userId;
    }

    public void replace(String fingerprint, String items, Instant createdAt) {
        this.fingerprint = fingerprint;
        this.items = items;
        this.createdAt = createdAt;
    }
}
