package team.sprintory_backend.audit.models;

/**
 * Every action the audit log records; docs/audit-log-docs.md §4 says when each one is written
 * and what it contains. A new value needs a migration changing {@code ck_audit_log_entries_action}.
 */
public enum AuditAction {
    WORKSPACE_RENAMED(AuditArea.WORKSPACE),
    MEMBER_INVITED(AuditArea.WORKSPACE),
    MEMBER_JOINED(AuditArea.WORKSPACE),
    MEMBER_REMOVED(AuditArea.WORKSPACE),
    MEMBER_LEFT(AuditArea.WORKSPACE),
    WORKSPACE_ROLE_CHANGED(AuditArea.WORKSPACE),
    AI_SETTINGS_UPDATED(AuditArea.WORKSPACE),
    WORKSPACE_ARCHIVED(AuditArea.WORKSPACE),
    WORKSPACE_RESTORED(AuditArea.WORKSPACE),

    TEAM_CREATED(AuditArea.TEAM),
    TEAM_RENAMED(AuditArea.TEAM),
    TEAM_DELETED(AuditArea.TEAM),
    TEAM_MEMBER_ADDED(AuditArea.TEAM),
    TEAM_MEMBER_REMOVED(AuditArea.TEAM),

    PROJECT_CREATED(AuditArea.PROJECT),
    PROJECT_SETTINGS_CHANGED(AuditArea.PROJECT),
    PROJECT_MEMBER_ADDED(AuditArea.PROJECT),
    PROJECT_MEMBER_REMOVED(AuditArea.PROJECT),
    PROJECT_ROLES_CHANGED(AuditArea.PROJECT),
    /** A board column was deleted; the target is the project, the changes name the column and where its tasks went. */
    BOARD_COLUMN_DELETED(AuditArea.PROJECT),
    /** A Jira import created something; the target is the project, the changes are the counts. */
    JIRA_IMPORTED(AuditArea.PROJECT),
    /** A sprint was started; the target is the sprint. */
    SPRINT_STARTED(AuditArea.PROJECT),
    /** A planned sprint was deleted; the target is the sprint, by its name at that moment. */
    SPRINT_DELETED(AuditArea.PROJECT),
    /** A sprint was closed (PMP-41); the target is the sprint. */
    SPRINT_COMPLETED(AuditArea.PROJECT),
    /** A sprint was cancelled (PMP-41); the changes include the reason. */
    SPRINT_CANCELLED(AuditArea.PROJECT),
    /** A sprint's retrospective was closed (PMP-44); the target is the sprint. */
    RETRO_CLOSED(AuditArea.PROJECT),
    MILESTONE_CREATED(AuditArea.PROJECT),
    MILESTONE_UPDATED(AuditArea.PROJECT),
    MILESTONE_DELETED(AuditArea.PROJECT),
    MILESTONE_RESTORED(AuditArea.PROJECT),
    /** Allocations (PMP-52); the target is the allocated person. */
    ALLOCATION_CREATED(AuditArea.PROJECT),
    ALLOCATION_UPDATED(AuditArea.PROJECT),
    ALLOCATION_DELETED(AuditArea.PROJECT),
    REPORT_EXPORTED(AuditArea.PROJECT),
    GITHUB_REPOSITORY_CONNECTED(AuditArea.PROJECT),
    GITHUB_REPOSITORY_DISCONNECTED(AuditArea.PROJECT),
    GITHUB_AUTO_MOVE_CHANGED(AuditArea.PROJECT),
    SLACK_CHANNEL_CONNECTED(AuditArea.PROJECT),
    SLACK_CHANNEL_DISCONNECTED(AuditArea.PROJECT),
    SLACK_SWITCHES_CHANGED(AuditArea.PROJECT),
    GITHUB_BRANCH_COMMITS_CHANGED(AuditArea.PROJECT),
    PROJECT_LIFECYCLE_CHANGED(AuditArea.PROJECT),
    /** A project file was deleted; the target is the file, by name. */
    PROJECT_FILE_DELETED(AuditArea.PROJECT),

    TASK_DELETED(AuditArea.TASK),
    /** Written by the task restore endpoint (PMP-131). */
    TASK_RESTORED(AuditArea.TASK),

    PASSWORD_RESET(AuditArea.SECURITY),
    LOGIN_FAILED_REPEATED(AuditArea.SECURITY);

    private final AuditArea area;

    AuditAction(AuditArea area) {
        this.area = area;
    }

    public AuditArea area() {
        return area;
    }
}