package team.sprintory_backend.attachment.models;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;

import java.time.Instant;

/**
 * A project file attached to a task (docs/project-files-docs.md §3.7–3.9). Detaching deletes
 * the row; deleting the file deletes all of its rows. A soft-deleted task keeps its rows, so
 * restoring the task brings its files back.
 */
@Entity
@Table(name = "task_project_files")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TaskProjectFile {

    @EmbeddedId
    private TaskProjectFileId id;

    @MapsId("taskId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Task task;

    @MapsId("projectFileId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_file_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ProjectFile projectFile;

    /** Who attached it; null once the account no longer exists. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_by_id", updatable = false)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User linkedBy;

    @Column(name = "linked_at", nullable = false, updatable = false)
    private Instant linkedAt;

    public TaskProjectFile(Task task, ProjectFile projectFile, User linkedBy, Instant linkedAt) {
        this.id = new TaskProjectFileId(task.getId(), projectFile.getId());
        this.task = task;
        this.projectFile = projectFile;
        this.linkedBy = linkedBy;
        this.linkedAt = linkedAt;
    }
}
