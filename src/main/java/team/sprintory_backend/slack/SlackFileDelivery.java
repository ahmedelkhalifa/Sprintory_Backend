package team.sprintory_backend.slack;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.notification.models.NotificationChannel;
import team.sprintory_backend.notification.models.NotificationType;
import team.sprintory_backend.notification.services.NotificationEmails;
import team.sprintory_backend.notification.services.NotificationPreferenceService;
import team.sprintory_backend.notification.services.NotificationService;
import team.sprintory_backend.notification.services.NotificationSubject;
import team.sprintory_backend.project.models.ProjectRole;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.repositories.ProjectRepository;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Separate from webhook delivery. Claims, progress markers and outcomes commit before/after HTTP. */
@Service
public class SlackFileDelivery {
    // Temporary defensive spool budget until the real project-file storage limit is inspected.
    static final long MAX_SPOOL_BYTES=100L*1024*1024;
    private final SlackFileQueue queue;
    private final SlackStore connections;
    private final SlackFileClient client;
    private final SlackCrypto crypto;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final NotificationService notifications;
    private final NotificationPreferenceService preferences;
    private final NotificationEmails emails;
    private final TransactionTemplate tx;

    public SlackFileDelivery(SlackFileQueue queue,SlackStore connections,SlackFileClient client,SlackCrypto crypto,
            ProjectRepository projects,ProjectMemberRepository members,NotificationService notifications,
            NotificationPreferenceService preferences,NotificationEmails emails,PlatformTransactionManager manager){
        this.queue=queue;this.connections=connections;this.client=client;this.crypto=crypto;this.projects=projects;
        this.members=members;this.notifications=notifications;this.preferences=preferences;this.emails=emails;
        this.tx=new TransactionTemplate(manager);
    }
    private record Claim(SlackFileQueue.Job job,SlackStore.Connection connection,UUID token,String encryptedBot) {
        @Override public String toString(){return "Slack file claim "+job.id();}
    }
    private record DeliveryResult(String status,String code,long delay,long teamPause,String suspendStatus) {}

    boolean deliver(long id,SlackProjectFileSource source){
        Claim claim=tx.execute(s->claim(id));if(claim==null)return false;
        // Unexpected worker failure is left to lease recovery. In particular, once COMPLETING
        // is durable, recovery marks UNCERTAIN, not PENDING.
        DeliveryResult result=perform(claim,source);
        tx.executeWithoutResult(s->{
            var c=claim.connection();
            connections.lockProject(c.projectId());
            queue.lockWritableWorkspace(c.projectId());
            connections.lockConnection(c.channel().id());
            boolean updated=queue.finish(id,claim.token(),result.status(),result.code(),result.delay());
            if(updated&&result.suspendStatus()!=null&&queue.suspend(c,result.suspendStatus()))notifyManagers(c);
            queue.release(c.channel().teamId(),claim.token(),result.teamPause());
        });
        return true;
    }
    private Claim claim(long id){
        var candidate=queue.job(id);if(candidate==null)return null;
        var initial=connections.connection(candidate.connectionId());
        if(initial==null){queue.cancel(id,"not_eligible");return null;}
        String lifecycle=connections.lockProject(initial.projectId());
        boolean writable="ACTIVE".equals(lifecycle)&&queue.lockWritableWorkspace(initial.projectId());
        var c=connections.lockConnection(candidate.connectionId());
        var job=queue.lockDue(id);if(job==null)return null;
        if(!writable||!queue.eligible(c,job)){queue.cancel(id,"not_eligible");return null;}
        UUID token=UUID.randomUUID();if(!queue.reserve(c.channel().teamId(),token))return null;
        queue.claim(id,token);
        return new Claim(job,c,token,queue.encryptedBot(c.channel().id()));
    }
    private boolean checkpoint(Claim claim,String fileId,boolean complete){
        return Boolean.TRUE.equals(tx.execute(s->{
            boolean valid=queue.checkpoint(claim.job().id(),claim.token(),claim.connection(),fileId,complete);
            if(!valid)s.setRollbackOnly();
            return valid;
        }));
    }
    private DeliveryResult perform(Claim claim,SlackProjectFileSource source){
        var c=claim.connection();long project=c.projectId(),file=claim.job().sourceId();
        if(!checkpoint(claim,null,false))return cancelled();
        String token;
        try{token=crypto.decrypt(claim.encryptedBot(),c.identity()+":file-token");}
        catch(IllegalStateException e){return new DeliveryResult("FAILED","file_credentials_unreadable",0,0,"REAUTH_REQUIRED");}
        Path spool=null;
        try{
            String name;long length;
            try(var stored=source.open(project,file)){
                if(stored==null)return cancelled();
                name=stored.name();length=stored.length();
                if(length<=0||length>MAX_SPOOL_BYTES)return new DeliveryResult("FAILED","source_size_limit",0,0,null);
                spool=Files.createTempFile("sprintory-slack-",".spool");
                // Read no more than the validated size plus one byte. Never buffer the whole file.
                try(OutputStream out=Files.newOutputStream(spool)){
                    byte[] buffer=new byte[64*1024];long remaining=length;
                    while(remaining>0){
                        int read=stored.bytes().read(buffer,0,(int)Math.min(remaining,buffer.length));
                        if(read<=0)return new DeliveryResult("FAILED","source_size_mismatch",0,0,null);
                        out.write(buffer,0,read);remaining-=read;
                    }
                    if(stored.bytes().read()!=-1)return new DeliveryResult("FAILED","source_size_mismatch",0,0,null);
                }
            }
            if(!checkpoint(claim,null,false)||!source.exists(project,file))return cancelled();
            var allocated=client.allocate(token,name,length);
            if(!allocated.result().ok())return result(claim,allocated.result(),false);
            var allocation=allocated.allocation();
            if(!checkpoint(claim,allocation.fileId(),false))return cancelled();
            var uploaded=client.upload(allocation,spool,length);
            if(!uploaded.ok())return result(claim,uploaded,false);
            if(!source.exists(project,file))return cancelled();
            // The final marker must be committed before the single-use provider operation.
            if(!checkpoint(claim,allocation.fileId(),true))return cancelled();
            return result(claim,client.complete(token,allocation.fileId(),c.channel().channelId()),true);
        }catch(IOException e){return retry(claim,"source_io_error",0);}
        finally{if(spool!=null)try{Files.deleteIfExists(spool);}catch(IOException ignored){}}
    }
    private static DeliveryResult cancelled(){return new DeliveryResult("CANCELLED","not_eligible",0,0,null);}
    private static DeliveryResult retry(Claim claim,String code,long pause){
        int attempt=claim.job().attempts()+1;
        return new DeliveryResult(attempt>=6?"FAILED":"PENDING",code,Math.max(SlackDelivery.retryDelay(attempt),pause),pause,null);
    }
    private static DeliveryResult result(Claim claim,SlackFileClient.Result r,boolean completing){
        return switch(r.outcome()){
            case OK -> new DeliveryResult("SENT",null,0,0,null);
            case REAUTH_REQUIRED,CHANNEL_ACCESS_REQUIRED -> new DeliveryResult("FAILED",r.code(),0,0,r.outcome().name());
            case FAILED -> new DeliveryResult("FAILED",r.code(),0,0,null);
            case UNCERTAIN -> new DeliveryResult("UNCERTAIN",r.code(),0,0,null);
            // An explicit rate-limit rejection is known not to have shared the file.
            case RATE_LIMIT -> retry(claim,r.code(),r.retryAfterSeconds());
            case RETRY -> completing?new DeliveryResult("UNCERTAIN",r.code(),0,0,null):retry(claim,r.code(),0);
        };
    }
    private void notifyManagers(SlackStore.Connection c){
        var project=projects.findWithWorkspaceById(c.projectId()).orElse(null);if(project==null)return;
        var type=NotificationType.SLACK_FILE_SYNC_NEEDS_ATTENTION;var subject=NotificationSubject.project(project,null);
        String message="Slack file synchronization for channel "+c.channel().channelName()+" needs attention. Reconnect the channel and check the app's access.";
        for(Long id:members.findUserIdsByProjectIdAndRole(c.projectId(),ProjectRole.PROJECT_MANAGER)){
            notifications.create(id,type,subject,message,null);
            if(preferences.isEnabled(id,type.category(),NotificationChannel.EMAIL))emails.queue(id,type,subject,message,null);
        }
    }
}
