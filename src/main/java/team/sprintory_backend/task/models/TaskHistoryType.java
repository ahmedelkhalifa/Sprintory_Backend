package team.sprintory_backend.task.models;

/**
 * The kinds of task history entries (docs/task-history-docs.md §3.1). A new value needs a
 * migration changing {@code ck_task_history_type}.
 */
public enum TaskHistoryType {
    CREATED,
    /** One field changed; {@link TaskHistoryField} says which. */
    FIELD_CHANGED,
    COMMENT_DELETED,
    /** On the parent: a subtask was created, or a subtask deleted on its own was restored. */
    SUBTASK_ADDED,
    /** On the parent: one of its subtasks was deleted on its own. */
    SUBTASK_REMOVED,
    RESTORED,
    /** A file was attached (R25); {@code newValue} is its file name, {@code refId} the attachment id. */
    ATTACHMENT_ADDED,
    /** An attachment was deleted (R25); {@code oldValue} is its file name, {@code refId} the attachment id. */
    ATTACHMENT_REMOVED,
    /** Added to or removed from a sprint; old/new values are sprint name snapshots. */
    SPRINT_SCOPE_CHANGED,
    /**
     * Left an ended sprint unfinished (PMP-41); {@code oldValue} is the source sprint's name,
     * {@code newValue} the destination sprint's name (null for the backlog), {@code refId} the
     * source sprint id.
     */
    CARRIED_OVER,
    DEPENDENCY_ADDED,
    DEPENDENCY_REMOVED,
    TIME_ENTRY_ADDED,
    TIME_ENTRY_CHANGED,
    TIME_ENTRY_DELETED,
    /** A project file was attached; {@code newValue} is its file name, {@code refId} the project file id. */
    PROJECT_FILE_ATTACHED,
    /**
     * A project file was detached, or deleted while attached; {@code oldValue} is its file name,
     * {@code refId} the project file id.
     */
    PROJECT_FILE_DETACHED
}