package team.sprintory_backend.slack.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.notification.models.NotificationChannel;
import team.sprintory_backend.notification.models.NotificationType;
import team.sprintory_backend.notification.services.*;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.slack.exceptions.SlackException;
import team.sprintory_backend.slack.models.SlackConnection;
import team.sprintory_backend.slack.models.SlackEventKind;
import team.sprintory_backend.slack.models.SlackJob;
import team.sprintory_backend.slack.repositories.SlackStore;
import team.sprintory_backend.user.models.User;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/** Claims and completion use short transactions; HTTP never executes with project locks held. */
@Service
public class SlackDelivery {
    private final SlackStore store;
    private final SlackClient client;
    private final SlackCrypto crypto;
    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final NotificationService notifications;
    private final NotificationPreferenceService preferences;
    private final NotificationEmails emails;
    private final ObjectMapper mapper;
    private final String frontend;
    private final String projectPath;
    private final TransactionTemplate tx;
    public SlackDelivery(SlackStore store, SlackClient client, SlackCrypto crypto, ProjectAccess access, ProjectRepository projects,
        ProjectMemberRepository members, NotificationService notifications, NotificationPreferenceService preferences,
        NotificationEmails emails, ObjectMapper mapper, @Value("${app.frontend-url}") String frontend,
        @Value("${app.notifications.project-path}") String projectPath, PlatformTransactionManager manager) {
        this.projectPath = projectPath;
        this.store = store;
        this.client = client;
        this.crypto = crypto;
        this.access = access;
        this.projects = projects;
        this.members = members;
        this.notifications = notifications;
        this.preferences = preferences;
        this.emails = emails;
        this.mapper = mapper;
        this.frontend = frontend.replaceAll("/+$", "");
        this.tx = new TransactionTemplate(manager);
    }

    private record Claim(SlackConnection connection, Long id, UUID token, int attempts, String payload) {
    }

    boolean deliver(long id) {
        Claim claim = tx.execute(s -> claim(id));
        if (claim == null) {
            return false;
        }
        send(claim);
        return true;
    }

    private Claim claim(long id) {
        SlackJob candidate = store.job(id);
        if (candidate == null) {
            return null;
        }
        SlackConnection initial = store.connection(candidate.connectionId());
        if (initial == null) {
            return null;
        }
        String lifecycle = store.lockProject(initial.projectId());
        if (lifecycle == null) {
            return null;
        }
        SlackConnection c = store.lockConnection(candidate.connectionId());
        if (c == null) {
            return null;
        }
        SlackJob job = store.lockJob(id);
        if (job == null) {
            return null;
        }
        if (!c.connected() || c.generation() != job.generation() || !c.channel().switches().allows(job.kind(), job.subtask()) || (!"ACTIVE".equals(lifecycle) && job.kind() != SlackEventKind.LIFECYCLE)) {
            store.cancelJob(id);
            return null;
        }
        UUID token = UUID.randomUUID();
        if (!store.reserve(c, token)) {
            return null;
        }
        store.claim(id, token);
        return new Claim(c, id, token, job.attempts() + 1, job.message());
    }

    void test(User actor, long projectId, long id) {
        Claim claim = tx.execute(s -> {
            var checked = access.requireActive(projectId, actor, ProjectPermission.INTEGRATION_MANAGE);
            if (!client.configured()) {
                throw SlackException.unavailable();
            }
            SlackConnection c = store.lockConnection(projectId, id);
            if (c == null) {
                throw new ResourceNotFoundException("Slack channel not found.");
            }
            if (!c.connected()) {
                throw SlackException.broken();
            }
            UUID token = UUID.randomUUID();
            if (!store.reserve(c, token)) {
                throw SlackException.rate();
            }
            String link = frontend + projectPath.replace("{workspaceId}", String.valueOf(checked.project().getWorkspace().getId()))
            .replace("{projectId}", String.valueOf(projectId));
            String payload = mapper.writeValueAsString(SlackMessages.payload(SlackMessages.project(checked.project().getName(),
                "Slack test message", AuditTarget.displayName(actor)), link));
            return new Claim(c, null, token, 1, payload);
        });
        SlackClient.Result result = send(claim);
        switch (result.outcome()) {
            case SENT -> {
                return;
            }
            case BROKEN -> throw SlackException.broken();
            case RATE_LIMIT -> throw SlackException.rate();
            case RETRY -> throw SlackException.upstream();
            default -> throw SlackException.delivery();
        }
    }

    private SlackClient.Result send(Claim claim) {
        SlackConnection c = claim.connection();
        SlackClient.Result result;
        // Recheck immediately before calling the external transport. Generation fences stale credentials.
        if (claim.id() == null ?  !store.validTest(c):(!store.validClaim(claim.id(), claim.token()) || !store.validConnection(c))) {
            result = new SlackClient.Result(SlackClient.Outcome.FAILED, "cancelled", 0);
        } else {
            String webhook = null;
            try {
                webhook = crypto.decrypt(c.encrypted(), c.identity());
            } catch (IllegalStateException ignored) {
            }
            result = webhook == null ?  new SlackClient.Result(SlackClient.Outcome.BROKEN, "secret_unreadable", 0):client.send(webhook,
                claim.payload());
        }
        SlackClient.Result outcome = result;
        tx.executeWithoutResult(s -> {
            // Consistent lock order with the enqueue / lifecycle / channel-management paths.
            store.lockProject(c.projectId());
            store.lockConnection(c.channel().id());
            if (claim.id() != null) {
                store.finish(claim.id(), claim.token(), outcome, claim.attempts());
            }
            if (outcome.outcome() == SlackClient.Outcome.BROKEN && store.broken(c)) {
                notifyManagers(c);
            }
            store.release(c, claim.token(), outcome.outcome() == SlackClient.Outcome.RATE_LIMIT ?  outcome.retryAfter():0);
        });
        return result;
    }

    private void notifyManagers(SlackConnection c) {
        var project = projects.findWithWorkspaceById(c.projectId()).orElse(null);
        if (project == null) {
            return;
        }
        var type = NotificationType.SLACK_NEEDS_RECONNECTING;
        var subject = NotificationSubject.project(project, null);
        String message = "Slack channel " + c.channel().channelName() + " in " + c.channel().teamName() + " needs reconnecting.";
        for (Long id:members.findUserIdsByProjectIdAndRole(c.projectId(), ProjectRole.PROJECT_MANAGER)) {
            notifications.create(id, type, subject, message, null);
            if (preferences.isEnabled(id, type.category(), NotificationChannel.EMAIL)) {
                emails.queue(id, type, subject, message, null);
            }
        }
    }
}
