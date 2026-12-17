package team.sprintory_backend.notification.models;

/**
 * What a notification is about (docs/notifications-docs.md §5). Each type belongs to one
 * preference category. A new value needs a migration for {@code ck_notifications_type}.
 */
public enum NotificationType {
    TASK_ASSIGNED(NotificationCategory.ASSIGNMENT),
    TASK_STATUS_CHANGED(NotificationCategory.STATUS_CHANGE),
    TASK_UNBLOCKED(NotificationCategory.STATUS_CHANGE),
    /** A merged pull request left a blocked task, or one with open subtasks, where it was (R28). */
    GITHUB_MOVE_SKIPPED(NotificationCategory.STATUS_CHANGE),
    TASK_COMMENTED(NotificationCategory.COMMENT),
    MENTIONED(NotificationCategory.MENTION),
    PROJECT_MEMBER_ADDED(NotificationCategory.PROJECT_MEMBERSHIP),
    PROJECT_ROLES_CHANGED(NotificationCategory.PROJECT_MEMBERSHIP),
    PROJECT_LIFECYCLE_CHANGED(NotificationCategory.PROJECT_MEMBERSHIP),
    PROJECT_HANDOVER_READY(NotificationCategory.PROJECT_MEMBERSHIP),
    PROJECT_HANDOVER_FAILED(NotificationCategory.PROJECT_MEMBERSHIP),
    SLACK_NEEDS_RECONNECTING(NotificationCategory.PROJECT_MEMBERSHIP),
    SLACK_FILE_SYNC_NEEDS_ATTENTION(NotificationCategory.PROJECT_MEMBERSHIP),
    /** Someone allocated you to the project or one of its tasks (PMP-52). */
    ALLOCATION_ADDED(NotificationCategory.PROJECT_MEMBERSHIP),
    ALLOCATION_CHANGED(NotificationCategory.PROJECT_MEMBERSHIP),
    ALLOCATION_REMOVED(NotificationCategory.PROJECT_MEMBERSHIP),
    SPRINT_STARTED(NotificationCategory.SPRINT),
    SPRINT_COMPLETED(NotificationCategory.SPRINT),
    SPRINT_CANCELLED(NotificationCategory.SPRINT),
    /** Daily, to the Scrum Masters, while the active sprint is past its end date (PMP-41). */
    SPRINT_OVERDUE(NotificationCategory.SPRINT),
    /** When a sprint ends, to the other retro managers: time to run its retrospective (PMP-44). */
    RETRO_REMINDER(NotificationCategory.SPRINT),
    /** A sprint's retrospective was opened (PMP-44). */
    RETRO_OPENED(NotificationCategory.SPRINT),
    /** A sprint's retrospective was closed (PMP-44). */
    RETRO_CLOSED(NotificationCategory.SPRINT),
    WORKSPACE_INVITATION(NotificationCategory.INVITATION),
    PASSWORD_RESET(NotificationCategory.SECURITY),
    LOGIN_FAILED_REPEATED(NotificationCategory.SECURITY);

    private final NotificationCategory category;

    NotificationType(NotificationCategory category) {
        this.category = category;
    }

    public NotificationCategory category() {
        return category;
    }
}