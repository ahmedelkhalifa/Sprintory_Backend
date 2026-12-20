package team.sprintory_backend.ai.chat.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import team.sprintory_backend.ai.agent.dto.AgentAnswer;
import team.sprintory_backend.ai.agent.dto.AgentMessage;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.ai.agent.repositories.AiProposalRepository;
import team.sprintory_backend.ai.agent.services.AgentService;
import team.sprintory_backend.ai.chat.dto.ChatDtos.*;
import team.sprintory_backend.ai.chat.repositories.ConversationStore;
import team.sprintory_backend.ai.chat.repositories.ConversationStore.SavedMessage;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.user.models.User;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ConversationService {
    private final ConversationStore store;
    private final ProjectAccess access;
    private final AgentService agent;
    private final ProposalService proposalService;
    private final AiProposalRepository proposals;
    private final ProjectRepository projects;
    private final AssistantTransactions tx;
    private final Duration lease;

    public ConversationService(ConversationStore store, ProjectAccess access, AgentService agent,
                               ProposalService proposalService, AiProposalRepository proposals, ProjectRepository projects,
                               AssistantTransactions tx, @Value("${app.ai.answer-timeout}") Duration timeout) {
        this.store=store;
        this.access=access;
        this.agent=agent;
        this.proposalService=proposalService;
        this.proposals=proposals;
        this.projects=projects;
        this.tx=tx;
        this.lease=timeout.plusSeconds(30);
    }

    private Set<String> scope(User user,long project) {
        return ChatVisibility.snapshot(access.requireMember(project,user,ProjectPermission.VIEW_WORK));
    }

    public PageResponse<ConversationResponse> list(User user,long project,int page,int size) {
        paging(page,size);
        return tx.read(() -> {
            scope(user,project);
            Instant now=Instant.now();
            return page(store.list(project,user.getId(),now,size,(long)page*size).stream()
                    .map(ConversationStore.Conversation::response).toList(),page,size,store.count(project,user.getId(),now));
        });
    }

    public ConversationResponse create(User user,long project) {
        return tx.write(() -> {
            scope(user,project);
            return store.create(project,user.getId(),Instant.now()).response();
        });
    }

    public ConversationResponse rename(User user,long project,UUID id,String title) {
        String clean=validate(title,120);
        return tx.write(() -> {
            scope(user,project);
            Instant now=Instant.now();
            store.require(project,user.getId(),id,now,true);
            store.rename(id,clean);
            return store.require(project,user.getId(),id,now,false).response();
        });
    }

    public void delete(User user,long project,UUID id) {
        tx.write(() -> {
            scope(user,project);
            // Project, conversation, proposals: removing a member locks the project first too, then deletes both.
            projects.lockById(project);
            store.require(project,user.getId(),id,Instant.now(),true);
            proposals.expireOfConversation(id);
            store.delete(id);
        });
    }

    public PageResponse<MessageResponse> messages(User user,long project,UUID id,int page,int size) {
        paging(page,size);
        return tx.read(() -> {
            Set<String> scope=scope(user,project);
            store.require(project,user.getId(),id,Instant.now(),false);
            var messages=store.messages(id,size,(long)page*size);
            return page(responses(user,project,scope,messages),page,size,store.messageCount(id));
        });
    }

    public ChatTurnResponse ask(User user,long project,UUID id,String raw) {
        String question=validate(raw,2000);
        UUID token=UUID.randomUUID();
        record Prepared(Set<String> scope,List<AgentMessage> history,List<String> proposals) {}
        Prepared prepared=tx.write(() -> {
            Set<String> scope=scope(user,project);
            Instant now=Instant.now();
            var c=store.require(project,user.getId(),id,now,true);
            if(c.reservation()!=null && c.reservedUntil().isAfter(now)) throw AiException.busy("A question is already being answered.");
            List<SavedMessage> saved=new ArrayList<>(store.messages(id,20,0));
            Collections.reverse(saved);
            List<SavedMessage> visible=saved.stream().filter(m -> scope.containsAll(m.visibility())).toList();
            store.reserve(id,token,now.plus(lease));
            return new Prepared(scope,visible.stream().map(m -> new AgentMessage(m.role(),m.text())).toList(),
                    cards(user,project,visible).stream().map(ConversationService::statusLine).toList());
        });
        try {
            AgentAnswer answer=agent.answer(user,project,prepared.history(),question,prepared.proposals(),prepared.scope());
            if(answer.text()==null || answer.text().isBlank()) throw AiException.unavailable();
            return tx.write(() -> {
                Set<String> current=scope(user,project);
                Instant now=Instant.now();
                var c=store.require(project,user.getId(),id,now,true);
                if(!token.equals(c.reservation()) || !c.reservedUntil().isAfter(now))
                    throw AiException.busy("The question reservation expired. Try again.");
                // Reject any mid-turn authorization changes, including a promotion that could have exposed new data.
                if(!current.equals(prepared.scope())) throw AiException.busy("Your project permissions changed. Try again.");
                var q=new SavedMessage(UUID.randomUUID(),id,AgentMessage.Role.USER,question,List.of(),List.of(),
                        List.of(),current,null,now);
                var a=new SavedMessage(UUID.randomUUID(),id,AgentMessage.Role.ASSISTANT,answer.text(),answer.sources(),
                        answer.steps(),answer.proposalIds(),current,answer.stopReason(),now);
                store.insert(q,c.nextSequence());
                store.insert(a,c.nextSequence()+1);
                store.finish(id,c.lastMessageAt()==null && !c.renamed()?autoTitle(question):c.title(),now,c.nextSequence()+2);
                var rows=responses(user,project,current,List.of(q,a));
                return new ChatTurnResponse(store.require(project,user.getId(),id,now,false).response(),rows.get(0),rows.get(1));
            });
        } finally {
            tx.write(() -> store.release(id,token));
        }
    }

    private List<MessageResponse> responses(User user,long project,Set<String> scope,List<SavedMessage> messages) {
        Map<UUID,ProposalResponse> cards=cards(user,project,
                messages.stream().filter(m -> scope.containsAll(m.visibility())).toList()).stream()
                .collect(Collectors.toMap(ProposalResponse::id,card -> card));
        return messages.stream().map(m -> {
            if(!scope.containsAll(m.visibility())) return new MessageResponse(m.id(),m.conversationId(),m.role(),
                    "This message is no longer available with your current permissions.",List.of(),List.of(),List.of(),List.of(),m.stopReason(),m.createdAt());
            var found=m.proposalIds().stream().map(cards::get).filter(Objects::nonNull).toList();
            return new MessageResponse(m.id(),m.conversationId(),m.role(),m.text(),m.sources(),m.steps(),
                    found.stream().map(ProposalResponse::id).toList(),found,m.stopReason(),m.createdAt());
        }).toList();
    }

    /** All proposals of these messages, oldest first, in one query. */
    private List<ProposalResponse> cards(User user,long project,List<SavedMessage> messages) {
        return proposalService.getAll(user,project,messages.stream().flatMap(m -> m.proposalIds().stream()).toList());
    }

    /** What became of a proposal, for the model: "Create 2 tasks: APPLIED (MOB-57 Login crash, MOB-58 Logout)". */
    private static String statusLine(ProposalResponse p) {
        String detail=switch(p.status()) {
            case APPLIED -> p.results().stream().map(r -> r.source().label()).collect(Collectors.joining(", "));
            case FAILED -> p.failureReason();
            default -> null;
        };
        return p.preview().summary()+": "+p.status()+(detail==null?"":" ("+detail+")");
    }

    /** Needs nothing for proposals: they expire after 7 days, long before their conversation is removed here. */
    @Scheduled(cron="0 20 4 * * *")
    public void cleanup() {
        tx.write(() -> { store.purge(Instant.now()); });
    }

    static String autoTitle(String question) {
        String title=question.replaceAll("\\s+"," ").strip();
        int count=title.codePointCount(0,title.length());
        return count<=80?title:title.substring(0,title.offsetByCodePoints(0,79))+"…";
    }
    private static String validate(String raw,int max) {
        if(raw==null || raw.isBlank() || raw.length()>max) throw new BadRequestException("Provide text of at most "+max+" characters.");
        return raw.strip();
    }
    static void paging(int page,int size) {
        if(page<0 || size<1 || size>100) throw new BadRequestException("Invalid page or size (1–100).");
    }
    private static <T> PageResponse<T> page(List<T> rows,int page,int size,long total) {
        return new PageResponse<>(rows,page,size,total,(int)Math.min(Integer.MAX_VALUE,(total+size-1)/size));
    }
}
