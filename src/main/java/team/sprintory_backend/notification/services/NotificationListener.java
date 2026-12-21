package team.sprintory_backend.notification.services;

import team.sprintory_backend.notification.events.TaskUnblocked;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import team.sprintory_backend.allocation.models.Allocation;
import team.sprintory_backend.notification.events.AllocationChanged;
import team.sprintory_backend.notification.events.Mentioned;
import team.sprintory_backend.notification.events.ProjectChatMentioned;
import team.sprintory_backend.notification.events.PasswordReset;
import team.sprintory_backend.notification.events.ProjectMemberAdded;
import team.sprintory_backend.notification.events.ProjectRolesChanged;
import team.sprintory_backend.notification.events.RepeatedLoginFailures;
import team.sprintory_backend.notification.events.RetroClosed;
import team.sprintory_backend.notification.events.RetroMentioned;
import team.sprintory_backend.notification.events.RetroOpened;
import team.sprintory_backend.notification.events.SprintCancelled;
import team.sprintory_backend.notification.events.SprintCompleted;
import team.sprintory_backend.notification.events.SprintOverdue;
import team.sprintory_backend.notification.events.SprintStarted;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.notification.events.TaskAssigned;
import team.sprintory_backend.notification.events.TaskAutoMoveSkipped;
import team.sprintory_backend.notification.events.TaskCommented;
import team.sprintory_backend.notification.events.TaskCreated;
import team.sprintory_backend.notification.events.TaskStatusChanged;
import team.sprintory_backend.notification.events.WorkspaceInvited;
import team.sprintory_backend.notification.models.NotificationChannel;
import team.sprintory_backend.notification.models.NotificationType;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;

/**
 * The Observer side of R27: one synchronous listener per event, running inside the publishing
 * action's transaction. It decides who is told, never the producer (docs/notifications-docs.md §5):
 * <ol>
 *   <li>the actor is excluded except for TASK_UNBLOCKED (security events have no actor);</li>
 *   <li>for project and task events, only people in the project right now;</li>
 *   <li>one notification per person per event: a mention replaces the comment notification;</li>
 *   <li>each recipient's preferences decide the channels: a bell entry, a queued email, both or
 *       neither. Emails are only queued here and sent later, so the mail server never touches
 *       the action.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationService notifications;
    private final NotificationEmails emails;
    private final NotificationPreferenceService preferences;
    private final TaskWatcherService watchers;
    private final ProjectMemberRepository projectMembers;
    private final UserRepository users;

    // --- tasks ---

    @EventListener
    public void on(TaskCreated event) {
        watchers.autoWatch(event.task(), event.actor());
    }

    @EventListener
    public void on(TaskAssigned event) {
        // Assigning yourself also makes you a watcher; it just sends nothing.
        watchers.autoWatch(event.task(), event.assignee());
        deliver(NotificationType.TASK_ASSIGNED, NotificationSubject.task(event.task(), event.actor()),
                List.of(event.assignee().getId()),
                NotificationMessages.assigned(event.actor(), event.task()), null);
    }

    @EventListener
    public void on(TaskStatusChanged event) {
        deliver(NotificationType.TASK_STATUS_CHANGED, NotificationSubject.task(event.task(), event.actor()),
                watchers.watcherIdsOf(event.task().getId()),
                NotificationMessages.statusChanged(event.actorName(), event.task(), event.fromStatus(), event.toStatus()),
                null);
    }

    /** No actor (GitHub did it), so every watcher is told, the assignee included. */
    @EventListener
    public void on(TaskAutoMoveSkipped event) {
        deliver(NotificationType.GITHUB_MOVE_SKIPPED, NotificationSubject.task(event.task(), null),
                watchers.watcherIdsOf(event.task().getId()),
                NotificationMessages.autoMoveSkipped(event.prNumber(), event.task(), event.blockerKeys(),
                        event.openSubtasks()),
                null);
    }

    @EventListener
    public void on(TaskUnblocked event) {
        var assigneeIds = event.task().orderedAssignees().stream()
                .map(team.sprintory_backend.user.models.User::getId).toList();
        if (assigneeIds.isEmpty()) return;
        // PMP-45 requires telling the assignee even if they completed the blocker themselves.
        deliver(NotificationType.TASK_UNBLOCKED, NotificationSubject.task(event.task(), event.actor()),
                assigneeIds, event.task().getKey() + " is no longer blocked.", null, false);
    }

    @EventListener
    public void on(TaskCommented event) {
        watchers.autoWatch(event.task(), event.actor());
        NotificationSubject subject = NotificationSubject.task(event.task(), event.actor());
        String excerpt = NotificationMessages.excerpt(event.plainText());

        deliver(NotificationType.MENTIONED, subject, event.mentionedUserIds(),
                NotificationMessages.mentioned(event.actor(), event.task()), excerpt);

        Set<Long> watching = new LinkedHashSet<>(watchers.watcherIdsOf(event.task().getId()));
        watching.removeAll(event.mentionedUserIds());
        deliver(NotificationType.TASK_COMMENTED, subject, watching,
                NotificationMessages.commented(event.actor(), event.task()), excerpt);
    }

    @EventListener
    public void on(Mentioned event) {
        deliver(NotificationType.MENTIONED, NotificationSubject.task(event.task(), event.actor()),
                event.userIds(), NotificationMessages.mentioned(event.actor(), event.task()),
                NotificationMessages.excerpt(event.plainText()));
    }

    /** A chat has no task: the notification is about the project and opens it. */
    @EventListener
    public void on(ProjectChatMentioned event) {
        NotificationSubject subject = event.channelId() == null
                ? NotificationSubject.project(event.project(), event.actor())
                : NotificationSubject.chat(event.project(), event.actor(), event.channelId(),
                        event.channelName(), event.messageId());
        String text = event.channelId() == null
                ? NotificationMessages.mentionedInChat(event.actor(), event.project())
                : NotificationMessages.mentionedInChat(event.actor(), event.project(), event.channelName());
        deliver(NotificationType.MENTIONED, subject, event.userIds(), text,
                NotificationMessages.excerpt(event.plainText()));
    }

    // --- projects ---

    @EventListener
    public void on(ProjectMemberAdded event) {
        deliver(NotificationType.PROJECT_MEMBER_ADDED, NotificationSubject.project(event.project(), event.actor()),
                List.of(event.member().getId()), NotificationMessages.memberAdded(event.actor(), event.project()),
                null);
    }

    @EventListener
    public void on(ProjectRolesChanged event) {
        deliver(NotificationType.PROJECT_ROLES_CHANGED, NotificationSubject.project(event.project(), event.actor()),
                List.of(event.member().getId()),
                NotificationMessages.rolesChanged(event.actor(), event.project(), event.roles()), null);
    }

    // --- allocations (PMP-52) ---

    /** To the allocated person only; a task allocation points to the task, a project allocation to the project. */
    @EventListener
    public void on(AllocationChanged event) {
        Allocation allocation = event.allocation();
        NotificationSubject subject = allocation.isTaskAllocation()
                ? NotificationSubject.task(allocation.getTask(), event.actor())
                : NotificationSubject.project(allocation.getProject(), event.actor());
        NotificationType type = switch (event.kind()) {
            case ADDED -> NotificationType.ALLOCATION_ADDED;
            case CHANGED -> NotificationType.ALLOCATION_CHANGED;
            case REMOVED -> NotificationType.ALLOCATION_REMOVED;
        };
        String message = switch (event.kind()) {
            case ADDED -> NotificationMessages.allocationAdded(event.actor(), allocation);
            case CHANGED -> NotificationMessages.allocationChanged(event.actor(), allocation);
            case REMOVED -> NotificationMessages.allocationRemoved(event.actor(), allocation);
        };
        deliver(type, subject, List.of(allocation.getUser().getId()), message, null);
    }

    // --- sprints (PMP-119, PMP-122) ---

    @EventListener
    public void on(SprintStarted event) {
        notifyProject(NotificationType.SPRINT_STARTED, NotificationSubject.project(event.project(), event.actor()),
                NotificationMessages.sprintStarted(event.actor(), event.project(), event.sprintName()));
    }

    @EventListener
    public void on(SprintCompleted event) {
        notifyProject(NotificationType.SPRINT_COMPLETED, NotificationSubject.sprint(event.sprint(), event.actor()),
                NotificationMessages.sprintCompleted(event.actor(), event.project(), event.sprint().getName()));
        remindRetroManagers(event.project(), event.actor(), event.sprint());
    }

    @EventListener
    public void on(SprintCancelled event) {
        notifyProject(NotificationType.SPRINT_CANCELLED, NotificationSubject.sprint(event.sprint(), event.actor()),
                NotificationMessages.sprintCancelled(event.actor(), event.project(), event.sprint().getName()));
        remindRetroManagers(event.project(), event.actor(), event.sprint());
    }

    // --- retrospectives (PMP-44) ---

    @EventListener
    public void on(RetroOpened event) {
        notifyProject(NotificationType.RETRO_OPENED, NotificationSubject.sprint(event.sprint(), event.actor()),
                NotificationMessages.retroOpened(event.actor(), event.project(), event.sprint().getName()));
    }

    @EventListener
    public void on(RetroClosed event) {
        notifyProject(NotificationType.RETRO_CLOSED, NotificationSubject.sprint(event.sprint(), event.actor()),
                NotificationMessages.retroClosed(event.actor(), event.project(), event.sprint().getName()));
    }

    @EventListener
    public void on(RetroMentioned event) {
        deliver(NotificationType.MENTIONED, NotificationSubject.sprint(event.sprint(), event.actor()),
                event.userIds(), NotificationMessages.mentionedInRetro(event.actor(), event.sprint().getName()),
                NotificationMessages.excerpt(event.plainText()));
    }

    /**
     * When a sprint ends, everyone who may open its retro, except the person who ended it (they
     * get the prompt instead). The roles come from the matrix, never from role names.
     */
    private void remindRetroManagers(Project project, User actor, Sprint sprint) {
        List<ProjectRole> managers = Arrays.stream(ProjectRole.values())
                .filter(role -> role.permissions().contains(ProjectPermission.RETRO_MANAGE))
                .toList();
        deliver(NotificationType.RETRO_REMINDER, NotificationSubject.sprint(sprint, actor),
                projectMembers.findUserIdsByProjectIdAndRoleIn(project.getId(), managers),
                NotificationMessages.retroReminder(project, sprint.getName()), null);
    }

    /** The daily reminder (PMP-41) goes to the Scrum Masters only; it has no actor. */
    @EventListener
    public void on(SprintOverdue event) {
        deliver(NotificationType.SPRINT_OVERDUE, NotificationSubject.project(event.project(), null),
                projectMembers.findUserIdsByProjectIdAndRole(event.project().getId(), ProjectRole.SCRUM_MASTER),
                NotificationMessages.sprintOverdue(event.project(), event.sprintName(), event.daysOverdue()), null);
    }

    // --- workspace and security: no project, so no member filter ---

    @EventListener
    public void on(WorkspaceInvited event) {
        // An email without an account gets only the invitation email, sent by the invite action.
        users.findByEmail(event.email()).ifPresent(invitee ->
                deliver(NotificationType.WORKSPACE_INVITATION,
                        NotificationSubject.workspace(event.workspace(), event.inviter()),
                        List.of(invitee.getId()), NotificationMessages.invited(event.inviter(), event.workspace()),
                        null));
    }

    @EventListener
    public void on(PasswordReset event) {
        deliver(NotificationType.PASSWORD_RESET, NotificationSubject.system(), List.of(event.user().getId()),
                NotificationMessages.passwordReset(), null);
    }

    @EventListener
    public void on(RepeatedLoginFailures event) {
        deliver(NotificationType.LOGIN_FAILED_REPEATED, NotificationSubject.system(),
                List.of(event.user().getId()), NotificationMessages.loginFailures(event.failedAttempts()), null);
    }

    // --- delivery ---

    /** Every member of the subject's project (but the actor). */
    private void notifyProject(NotificationType type, NotificationSubject subject, String message) {
        deliver(type, subject, projectMembers.findUserIdsByProjectId(subject.project().getId()), message, null);
    }

    private void deliver(NotificationType type, NotificationSubject subject, Collection<Long> candidates,
                         String message, String excerpt) {
        deliver(type, subject, candidates, message, excerpt, true);
    }

    private void deliver(NotificationType type, NotificationSubject subject, Collection<Long> candidates,
                         String message, String excerpt, boolean excludeActor) {
        // Ordinary project notifications stop when work is closed. Lifecycle/handover notices
        // are delivered explicitly by their own services, not through this ordinary event path.
        if (subject.project() != null && subject.project().getLifecycleStatus()
                != team.sprintory_backend.project.models.ProjectLifecycleState.ACTIVE) return;
        Set<Long> recipients = new LinkedHashSet<>(candidates);
        if (excludeActor && subject.actor() != null) {
            recipients.remove(subject.actor().getId());
        }
        if (recipients.isEmpty()) {
            return;
        }
        if (subject.project() != null) {
            recipients.retainAll(projectMembers.findUserIdsByProjectId(subject.project().getId()));
        }
        for (Long recipientId : recipients) {
            if (preferences.isEnabled(recipientId, type.category(), NotificationChannel.IN_APP)) {
                notifications.create(recipientId, type, subject, message, excerpt);
            }
            // The invitation's email is the invitation itself, already sent by the invite action.
            if (type != NotificationType.WORKSPACE_INVITATION
                    && preferences.isEnabled(recipientId, type.category(), NotificationChannel.EMAIL)) {
                emails.queue(recipientId, type, subject, message, excerpt);
            }
        }
    }
}