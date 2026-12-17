package team.sprintory_backend.slack.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.audit.models.*;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.slack.dto.SlackAuthorization;
import team.sprintory_backend.slack.dto.SlackChannel;
import team.sprintory_backend.slack.dto.SlackSettings;
import team.sprintory_backend.slack.dto.SlackSwitches;
import team.sprintory_backend.slack.exceptions.SlackException;
import team.sprintory_backend.slack.models.SlackConnection;
import team.sprintory_backend.slack.repositories.SlackChannelRepository;
import team.sprintory_backend.slack.repositories.SlackStore;
import team.sprintory_backend.user.models.User;

import java.util.List;

@Service
public class SlackService {
    private final SlackStore store;
    private final SlackChannelRepository channels;
    private final SlackClient client;
    private final SlackCrypto crypto;
    private final ProjectAccess access;
    private final AuditLogService audit;
    private final SlackDelivery delivery;
    private final TransactionTemplate tx;
    public SlackService(SlackStore store, SlackChannelRepository channels, SlackClient client, SlackCrypto crypto, ProjectAccess access, AuditLogService audit,
        SlackDelivery delivery, PlatformTransactionManager manager) {
        this.store = store;
        this.channels = channels;
        this.client = client;
        this.crypto = crypto;
        this.access = access;
        this.audit = audit;
        this.delivery = delivery;
        this.tx = new TransactionTemplate(manager);
    }

    @Transactional(readOnly = true)
    public SlackSettings settings(User actor, long projectId) {
        var checked = access.requireVisible(projectId, actor);
        boolean canManage = checked.can(ProjectPermission.INTEGRATION_MANAGE)
                && !checked.workspaceMember().getWorkspace().isArchived()
                && checked.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
        return new SlackSettings(client.configured(), canManage, channels.findChannels(projectId));
    }

    @Transactional
    public SlackAuthorization authorize(User actor, long projectId) {
        active(actor, projectId);
        String state = SlackCrypto.state();
        String url = client.authorize(state);
        store.state(SlackCrypto.hash(state), projectId, actor.getId());
        return new SlackAuthorization(url, state);
    }

    @Transactional
    public void cancel(User actor, long projectId, String state) {
        active(actor, projectId);
        if (!store.consume(SlackCrypto.hash(state), projectId, actor.getId())) {
            throw SlackException.invalidState();
        }
    }
    // Consume first in a committed transaction; the code exchange never holds project or DB locks.
    public SlackChannel callback(User actor, long projectId, String state, String code) {
        tx.executeWithoutResult(s -> {
            active(actor, projectId);
            if (!store.consume(SlackCrypto.hash(state), projectId, actor.getId())) {
                throw SlackException.invalidState();
            }
        });
        SlackClient.Installation installation = client.exchange(code);
        return tx.execute(s -> {
            Project project = active(actor, projectId);
            String identity = projectId + ":" + installation.teamId + ":" + installation.channelId;
            String encrypted = crypto.encrypt(installation.webhook, identity);
            String encryptedBot = installation.botToken == null ?  null:crypto.encrypt(installation.botToken, identity + ":file-token");
            SlackChannel channel = store.connect(projectId, actor.getId(), SlackMessages.label(AuditTarget.displayName(actor)),
                installation, encrypted, encryptedBot);
            audit.record(project.getWorkspace(), actor, AuditAction.SLACK_CHANNEL_CONNECTED, AuditTarget.project(project),
                project, AuditChange.of("slackChannel", null, label(channel)));
            return channel;
        });
    }

    @Transactional
    public SlackChannel switches(User actor, long projectId, long id, SlackSwitches switches) {
        return switches(actor, projectId, id, switches, switches.fileSync());
    }

    @Transactional
    public SlackChannel switches(User actor, long projectId, long id, SlackSwitches requested, Boolean fileSync) {
        Project project = active(actor, projectId);
        SlackConnection c = owned(projectId, id);
        SlackSwitches old = c.channel().switches();
        boolean enable = fileSync == null ?  old.fileSync():fileSync;
        if (enable && !old.fileSync()) {
            if (!c.connected()) {
                throw SlackException.broken();
            }
            if (!client.configured() || !"READY".equals(c.channel().fileSyncStatus())) {
                throw SlackException.fileUnavailable();
            }
        }
        SlackSwitches switches = new SlackSwitches(requested.sprintEvents(), requested.taskDone(), requested.projectLifecycle(),
            requested.taskCreatedAssigned(), requested.includeSubtasks(), enable);
        if (!old.equals(switches)) {
            store.switches(id, switches);
            audit.record(project.getWorkspace(), actor, AuditAction.SLACK_SWITCHES_CHANGED, AuditTarget.project(project),
                project,
                AuditChange.of("slackChannel", label(c.channel()), label(c.channel())), AuditChange.of("switches", old.toString(),
                switches.toString()));
        }
        return store.connection(id).channel();
    }

    @Transactional
    public void disconnect(User actor, long projectId, long id) {
        Project project = active(actor, projectId);
        SlackConnection c = owned(projectId, id);
        store.disconnect(id);
        audit.record(project.getWorkspace(), actor, AuditAction.SLACK_CHANNEL_DISCONNECTED, AuditTarget.project(project),
            project, AuditChange.of("slackChannel", label(c.channel()), null));
    }

    public void test(User actor, long projectId, long id) {
        delivery.test(actor, projectId, id);
    }

    private Project active(User actor, long projectId) {
        return access.requireActive(projectId, actor, ProjectPermission.INTEGRATION_MANAGE).project();
    }

    private SlackConnection owned(long project, long id) {
        SlackConnection c = store.lockConnection(project, id);
        if (c == null) {
            throw new ResourceNotFoundException("Slack channel not found.");
        }
        return c;
    }

    private static String label(SlackChannel c) {
        return c.teamId() + "/" + c.channelId();
    }
}
