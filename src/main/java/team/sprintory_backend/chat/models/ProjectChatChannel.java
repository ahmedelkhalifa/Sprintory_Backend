package team.sprintory_backend.chat.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "project_chat_channels")
@Getter
@Setter
@NoArgsConstructor
public class ProjectChatChannel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "project_id", nullable = false, updatable = false)
    private Long projectId;
    @Column(nullable = false, length = 60)
    private String name;
    @Column(name = "is_default", nullable = false, updatable = false)
    private boolean defaultChannel;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "archived_at")
    private Instant archivedAt;
}
