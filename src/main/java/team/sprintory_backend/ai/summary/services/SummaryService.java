package team.sprintory_backend.ai.summary.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.services.AssistantSettingsService;
import team.sprintory_backend.ai.chat.services.AssistantTransactions;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.*;
import team.sprintory_backend.ai.summary.repositories.SummaryStore;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.user.models.User;

import java.time.*;
import java.util.*;

@Service
public class SummaryService {
    private final AssistantTransactions tx;
    private final ProjectAccess access;
    private final SprintRepository sprints;
    private final SummaryStore store;
    private final SummaryPackLoader loader;
    private final AssistantSettingsService settings;
    private final SummaryModel model;
    private final Duration lease;

    public SummaryService(AssistantTransactions tx,ProjectAccess access,SprintRepository sprints,SummaryStore store,
                          SummaryPackLoader loader,AssistantSettingsService settings,SummaryModel model,
                          @Value("${app.ai.answer-timeout}") Duration timeout) {
        this.tx=tx;
        this.access=access;
        this.sprints=sprints;
        this.store=store;
        this.loader=loader;
        this.settings=settings;
        this.model=model;
        this.lease=timeout.plusMinutes(2);
    }

    private ProjectAccessResult caller(User user,long project) {
        return access.requireMember(project,user,ProjectPermission.VIEW_WORK);
    }

    private Long sprint(ProjectAccessResult caller,Kind kind,Long requested) {
        if(kind!=Kind.SPRINT) {
            if(requested!=null) throw new BadRequestException("sprintId is only allowed for a sprint summary.");
            return null;
        }
        long project=caller.project().getId();
        if(caller.project().getTemplate()!=ProjectTemplate.SCRUM)
            throw new ResourceNotFoundException("Sprint not found.");
        var selected=requested==null?sprints.findFirstByProjectIdAndStatus(project,SprintStatus.ACTIVE)
                .orElseThrow(()->new ResourceNotFoundException("No active sprint.")):
                sprints.findById(requested).filter(s->s.getProject().getId().equals(project))
                        .orElseThrow(()->new ResourceNotFoundException("Sprint not found."));
        if(selected.getStatus()==SprintStatus.PLANNED) throw new SprintConflictException("Sprint has not started.");
        return selected.getId();
    }

    public LatestSummaryResponse latest(User user,long project,Kind kind,Long requested) {
        return tx.read(()->{
            Long id=sprint(caller(user,project),kind,requested);
            return new LatestSummaryResponse(store.latest(project,kind,id).map(SummaryStore.Saved::response).orElse(null));
        });
    }

    public SummaryResponse generate(User user,long project,Kind kind,Long requested) {
        UUID token=UUID.randomUUID();
        Long selected=tx.write(()->{
            Long id=sprint(caller(user,project),kind,requested);
            store.reserve(project,user.getId(),kind,token,Instant.now(),lease);
            return id;
        });
        record Prepared(SummaryPack pack,long workspace,boolean useModel) {}
        try {
            Prepared prepared=tx.read(()->{
                var checked=caller(user,project);
                sprint(checked,kind,selected);
                var pack=loader.load(user,checked,kind,selected);
                var workspace=checked.project().getWorkspace();
                boolean permitted=workspace.isAiEnabled() && settings.available();
                if(permitted) {
                    try { settings.requireBudget(workspace); }
                    catch(AiException e) { permitted=false; }
                }
                return new Prepared(pack,workspace.getId(),permitted);
            });
            Optional<String> ai=prepared.useModel()?model.generate(prepared.pack(),prepared.workspace(),project,user.getId()):Optional.empty();
            String text=ai.orElseGet(()->BasicSummary.render(prepared.pack()));
            Mode mode=ai.isPresent()?Mode.AI:Mode.BASIC;
            return tx.write(()->{
                var checked=caller(user,project);
                sprint(checked,kind,selected);
                Instant now=Instant.now();
                store.complete(project,user.getId(),kind,token,now);
                SummaryPack p=prepared.pack();
                var result=new SummaryResponse(UUID.randomUUID(),project,kind,selected,text,mode,p.keyNumbers(),
                        p.sources(),new Author(user.getId(),AuditTarget.displayName(user)),now,p.reportDate(),
                        p.from(),p.to(),p.comparisonAt());
                store.save(result,p.riskKeys());
                return result;
            });
        } finally {
            tx.write(()->store.release(project,user.getId(),kind,token));
        }
    }
}
