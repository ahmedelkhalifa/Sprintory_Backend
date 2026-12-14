package team.sprintory_backend.slack;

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
import team.sprintory_backend.user.models.User;
import java.util.List;

@Service
public class SlackService {
    private final SlackStore store;
    private final SlackClient client;
    private final SlackCrypto crypto;
    private final ProjectAccess access;
    private final AuditLogService audit;
    private final SlackDelivery delivery;
    private final TransactionTemplate tx;
    public SlackService(SlackStore store,SlackClient client,SlackCrypto crypto,ProjectAccess access,AuditLogService audit,SlackDelivery delivery,PlatformTransactionManager manager){
        this.store=store;this.client=client;this.crypto=crypto;this.access=access;this.audit=audit;this.delivery=delivery;this.tx=new TransactionTemplate(manager);
    }
    public record Settings(boolean configured,boolean canManage,List<SlackStore.Channel> channels) {}
    public record Authorization(String authorizeUrl,String state) {}
    @Transactional(readOnly=true)
    public Settings settings(User actor,long projectId){
        var checked=access.requireVisible(projectId,actor);
        boolean canManage=checked.can(ProjectPermission.INTEGRATION_MANAGE)&&!checked.workspaceMember().getWorkspace().isArchived()&&checked.project().getLifecycleStatus()==ProjectLifecycleState.ACTIVE;
        return new Settings(client.configured(),canManage,store.connections(projectId).stream().map(SlackStore.Connection::channel).toList());
    }
    @Transactional
    public Authorization authorize(User actor,long projectId){
        active(actor,projectId);
        String state=SlackCrypto.state();String url=client.authorize(state);
        store.state(SlackCrypto.hash(state),projectId,actor.getId());return new Authorization(url,state);
    }
    @Transactional
    public void cancel(User actor,long projectId,String state){active(actor,projectId);if(!store.consume(SlackCrypto.hash(state),projectId,actor.getId()))throw SlackException.invalidState();}
    // Consume first in a committed transaction; the code exchange never holds project or DB locks.
    public SlackStore.Channel callback(User actor,long projectId,String state,String code){
        tx.executeWithoutResult(s->{active(actor,projectId);if(!store.consume(SlackCrypto.hash(state),projectId,actor.getId()))throw SlackException.invalidState();});
        SlackClient.Installation installation=client.exchange(code);
        return tx.execute(s->{
            Project project=active(actor,projectId);
            String encrypted=crypto.encrypt(installation.webhook,projectId+":"+installation.teamId+":"+installation.channelId);
            SlackStore.Channel channel=store.connect(projectId,actor.getId(),SlackMessages.label(AuditTarget.displayName(actor)),installation,encrypted);
            audit.record(project.getWorkspace(),actor,AuditAction.SLACK_CHANNEL_CONNECTED,AuditTarget.project(project),project,AuditChange.of("slackChannel",null,label(channel)));
            return channel;
        });
    }
    @Transactional
    public SlackStore.Channel switches(User actor,long projectId,long id,SlackStore.Switches switches){
        Project project=active(actor,projectId);SlackStore.Connection c=owned(projectId,id);
        SlackStore.Switches old=c.channel().switches();
        if(!old.equals(switches)){
            store.switches(id,switches);
            audit.record(project.getWorkspace(),actor,AuditAction.SLACK_SWITCHES_CHANGED,AuditTarget.project(project),project,
                    AuditChange.of("slackChannel",label(c.channel()),label(c.channel())),AuditChange.of("switches",old.toString(),switches.toString()));
        }
        return store.connection(id).channel();
    }
    @Transactional
    public void disconnect(User actor,long projectId,long id){
        Project project=active(actor,projectId);SlackStore.Connection c=owned(projectId,id);store.disconnect(id);
        audit.record(project.getWorkspace(),actor,AuditAction.SLACK_CHANNEL_DISCONNECTED,AuditTarget.project(project),project,AuditChange.of("slackChannel",label(c.channel()),null));
    }
    public void test(User actor,long projectId,long id){delivery.test(actor,projectId,id);}
    private Project active(User actor,long projectId){return access.requireActive(projectId,actor,ProjectPermission.INTEGRATION_MANAGE).project();}
    private SlackStore.Connection owned(long project,long id){SlackStore.Connection c=store.lockConnection(project,id);if(c==null)throw new ResourceNotFoundException("Slack channel not found.");return c;}
    private static String label(SlackStore.Channel c){return c.teamId()+"/"+c.channelId();}
}
