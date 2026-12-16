package team.sprintory_backend.slack;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.notification.events.*;
import team.sprintory_backend.project.models.*;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.user.models.User;
import tools.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Synchronous listener: the outbox insert commits/rolls back with the source action. */
@Component
@Transactional(propagation=Propagation.MANDATORY)
public class SlackEventListener {
    private final SlackStore store;
    private final SlackClient client;
    private final ObjectMapper mapper;
    private final String frontend;
    public SlackEventListener(SlackStore store,SlackClient client,ObjectMapper mapper,@Value("${app.frontend-url}") String frontend){
        this.store=store;this.client=client;this.mapper=mapper;this.frontend=frontend.replaceAll("/+$","");
    }
    @EventListener public void on(TaskCreated e){task(e.task(),SlackStore.Kind.TASK_CREATED_ASSIGNED,e.task().getAssignees().isEmpty()?"was created":"was created and assigned",actor(e.actor()));}
    @EventListener public void on(TaskAssigned e){if(!e.initialAssignment()&&e.firstInChange())task(e.task(),SlackStore.Kind.TASK_CREATED_ASSIGNED,"was assigned",actor(e.actor()));}
    @EventListener public void on(TaskStatusChanged e){if(e.fromCategory()!=null&&e.fromCategory()!=BoardColumnCategory.DONE&&e.toCategory()==BoardColumnCategory.DONE)task(e.task(),SlackStore.Kind.TASK_DONE,"was moved to Done",e.actorName());}
    @EventListener public void on(SprintStarted e){sprint(e.project(),e.sprintName(),"started",actor(e.actor()),null);}
    @EventListener public void on(SprintCompleted e){sprint(e.project(),e.sprint().getName(),"completed",actor(e.actor()),null);}
    @EventListener public void on(SprintCancelled e){sprint(e.project(),e.sprint().getName(),"cancelled",actor(e.actor()),null);}
    @EventListener public void on(SprintOverdue e){
        if(!client.configured()||!"ACTIVE".equals(store.lockProject(e.project().getId())))return;
        sprint(e.project(),e.sprintName(),"is overdue ("+e.daysOverdue()+" days)",null,"overdue:"+LocalDate.now(ZoneOffset.UTC));
    }
    @EventListener public void on(ProjectLifecycleChanged e){
        Project p=e.project();
        // Even when configuration is absent, discard old ordinary messages at closure.
        if(e.to()!=ProjectLifecycleState.ACTIVE)store.cancelOrdinary(p.getId());
        if(!client.configured())return;
        String action=e.from()==ProjectLifecycleState.ARCHIVED?"Project was restored":switch(e.to()){
            case ACTIVE->"Project was reopened";case COMPLETED->"Project was completed";case ARCHIVED->"Project was archived";};
        enqueue(p,SlackStore.Kind.LIFECYCLE,false,SlackMessages.project(p.getName(),action,actor(e.actor())),link(p),null);
    }
    private void task(Task t,SlackStore.Kind kind,String action,String actor){
        if(!client.configured())return;
        Project p=t.getProject();if(!active(p))return;
        enqueue(p,kind,t.getParent()!=null,SlackMessages.task(p.getName(),t.getKey(),t.getTitle(),action,actor),link(p)+"/tasks/"+t.getId(),null);
    }
    private void sprint(Project p,String name,String action,String actor,String dedup){
        if(!client.configured()||!active(p)||p.getTemplate()!=ProjectTemplate.SCRUM)return;
        enqueue(p,SlackStore.Kind.SPRINT,false,SlackMessages.project(p.getName(),"Sprint "+SlackMessages.safe(name)+" "+action,actor),link(p),dedup);
    }
    private void enqueue(Project p,SlackStore.Kind kind,boolean subtask,String message,String link,String dedup){
        if(!client.configured())return;
        store.enqueue(p.getId(),kind,subtask,mapper.writeValueAsString(SlackMessages.payload(message,link)),dedup);
    }
    private static boolean active(Project p){return p.getLifecycleStatus()==ProjectLifecycleState.ACTIVE&&!p.getWorkspace().isArchived();}
    private static String actor(User u){return u==null?"Sprintory":AuditTarget.displayName(u);}
    private String link(Project p){return frontend+"/workspaces/"+p.getWorkspace().getId()+"/projects/"+p.getId();}
}
