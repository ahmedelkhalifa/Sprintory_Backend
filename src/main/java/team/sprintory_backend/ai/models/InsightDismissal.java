package team.sprintory_backend.ai.models;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_insight_dismissals")
public class InsightDismissal {
    @EmbeddedId
    private InsightDismissalId id;
    @Column(name = "dismissed_at", nullable = false)
    private Instant dismissedAt;
    protected InsightDismissal() {}
}
