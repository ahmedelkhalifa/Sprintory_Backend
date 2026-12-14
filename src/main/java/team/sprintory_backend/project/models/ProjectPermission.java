package team.sprintory_backend.project.models;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The actions inside a project that roles grant (R03). Code checks a permission, never a role
 * name; which role holds which permission is defined once, in {@link ProjectRole}.
 * Several of these belong to features of later stories and are defined here ahead of them.
 */
public enum ProjectPermission {
    /** See the project itself and its member list. */
    VIEW_PROJECT,
    /** See the work inside it: tasks, comments, attachments, sprints, reports. */
    VIEW_WORK,
    /** Edit the name, description and other settings. */
    EDIT_SETTINGS,
    /** Complete and archive the project (R30). */
    ARCHIVE_PROJECT,
    /** Add people or a team, remove people. */
    MANAGE_MEMBERS,
    /** Change the members' project roles. */
    MANAGE_ROLES,
    /** Board columns and WIP limits (R16). */
    CONFIGURE_BOARD,
    /** Order and prioritize the product backlog (R13). */
    MANAGE_BACKLOG,
    /** Plan, start and close sprints (R14, R15). */
    MANAGE_SPRINTS,
    /**
     * Cancel an active sprint whose goal became obsolete (R15, PMP-41). Product Owner, plus the
     * Project Manager as an override; never the Scrum Master, who closes sprints instead.
     */
    CANCEL_SPRINTS,
    /** Create, edit and delete tasks (story 9). */
    EDIT_TASKS,
    /** Comment on tasks, and edit or delete one's own comments (R10). */
    COMMENT,
    /**
     * Delete anyone's comment, chat message or attachment, never edit it (R10 PMP-133, PMP-137,
     * R25 PMP-141). Project Manager only.
     */
    MODERATE_COMMENTS,
    /** Edit project charter goals, scope and stakeholders (PMP-116). */
    EDIT_CHARTER,
    /** Log time on tasks (R19). */
    LOG_TIME,
    /** Read other authors' time entries inside the project (PMP-50). */
    TIME_VIEW_ALL,
    /**
     * Open a sprint retrospective, add its action items, close it, and delete anyone's card
     * (R31, PMP-44). Project Manager, Product Owner and Scrum Master.
     */
    RETRO_MANAGE,
    /** Add, edit and delete one's own retrospective cards, and vote (R31, PMP-44). Everyone but the Viewer. */
    RETRO_CONTRIBUTE,
    /** Add or remove task dependencies (PMP-45). */
    DEPENDENCY_MANAGE,
    /** Create, edit, delete and restore milestones (R12, PMP-46). Project Manager and Product Owner. */
    MILESTONE_MANAGE,
    /** Link tasks to a milestone and unlink them (R12, PMP-46). Everyone but the Viewer. */
    MILESTONE_LINK,
    /**
     * Create, edit and delete allocations, and see all of them (R20, PMP-52). Project Manager, and
     * workspace admins in every project of their workspace.
     */
    ALLOCATION_MANAGE,
    /** See every allocation of the project, read-only (R20, PMP-52). Project Manager, Product Owner, Scrum Master. */
    ALLOCATION_VIEW_ALL,
    /** See one's own allocations (R20, PMP-52). Everyone but the Viewer; only its holders can be allocated. */
    ALLOCATION_VIEW_OWN,
    /**
     * Connect and disconnect GitHub repositories and switch auto-move on merge (R28, PMP-58).
     * Project Manager, and workspace admins in every project of their workspace.
     */
    INTEGRATION_MANAGE,
    /** Create, regenerate and delete one's own calendar feed of the project (R28, PMP-58). Everyone but the Viewer. */
    CALENDAR_FEED;

    /**
     * What a workspace admin may do in every project of their workspace, member or not: manage
     * it, allocate its people and connect its integrations, but not see its work unless they are
     * a member (story 7).
     */
    public static final Set<ProjectPermission> WORKSPACE_ADMIN = Collections.unmodifiableSet(EnumSet.of(
            VIEW_PROJECT, EDIT_SETTINGS, ARCHIVE_PROJECT, MANAGE_MEMBERS, MANAGE_ROLES, CONFIGURE_BOARD,
            ALLOCATION_MANAGE, INTEGRATION_MANAGE));
}