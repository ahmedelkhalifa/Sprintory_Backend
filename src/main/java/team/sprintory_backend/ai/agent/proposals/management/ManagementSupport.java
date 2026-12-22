package team.sprintory_backend.ai.agent.proposals.management;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Change;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.InputField;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.InputKind;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Choice;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.proposals.*;
import team.sprintory_backend.ai.agent.tools.*;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.allocation.dto.*;
import team.sprintory_backend.allocation.services.AllocationService;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.dto.MilestoneResponse;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.milestone.services.MilestoneService;
import team.sprintory_backend.project.dto.ProjectBoardColumnResponse;
import team.sprintory_backend.project.models.BoardColumnCategory;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectMember;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectMemberRepository;
import team.sprintory_backend.project.services.*;
import team.sprintory_backend.retro.dto.RetroResponse;
import team.sprintory_backend.retro.repositories.RetrospectiveRepository;
import team.sprintory_backend.retro.services.RetroService;
import team.sprintory_backend.sprint.dto.SprintResponse;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.timelog.dto.TimeEntryResponse;
import team.sprintory_backend.timelog.services.TimeEntryService;
import team.sprintory_backend.workspace.repositories.WorkspaceMemberRepository;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ManagementSupport {
    private final ObjectProvider<ProposalService> proposalService;
    private final ProjectAccess access;
    private final Validator validator;
    private final AiSources sources;
    private final TaskRepository tasks;
    private final SprintRepository sprintRows;
    private final SprintService sprints;
    private final MilestoneRepository milestoneRows;
    private final MilestoneService milestones;
    private final ProjectBoardService board;
    private final ProjectMemberRepository members;
    private final WorkspaceMemberRepository workspaceMembers;
    private final TimeEntryService time;
    private final AllocationService allocations;
    private final RetroService retros;
    private final RetrospectiveRepository retroRows;

    ProposalService proposals() { return proposalService.getObject(); }
    void authorize(AiToolContext c, ManagementAction<?, ?> action) {
        var current = access.requireMember(c.projectId(), c.user(), action.requiredPermission());
        if (!action.available(current)) throw new AccessDeniedException("This action is not available in this project.");
    }
    <T> T valid(T request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            var first = violations.iterator().next();
            throw new BadRequestException("'" + first.getPropertyPath() + "' " + first.getMessage() + ".");
        }
        return request;
    }
    static <T> T required(T value, String field) {
        if (value == null) throw new BadRequestException(field + " is required.");
        return value;
    }
    Project currentProject(AiToolContext c) {
        return access.requireMember(c.projectId(), c.user(), ProjectPermission.VIEW_WORK).project();
    }
    static ResourceNotFoundException missing(String what) { return new ResourceNotFoundException(what + " not found."); }
    Task task(AiToolContext c, Long id) {
        return tasks.findByIdAndProjectId(id, c.projectId()).orElseThrow(() -> missing("Task"));
    }
    List<Task> backlog(AiToolContext c) {
        return tasks.findProjectInBacklogOrder(c.projectId()).stream().filter(t -> t.getSprint() == null).toList();
    }
    @Transactional(readOnly = true)
    public List<Long> highestBacklog(AiToolContext c, int count) {
        access.requireMember(c.projectId(), c.user(), ProjectPermission.MANAGE_SPRINTS);
        if (count < 1 || count > 19) throw new BadRequestException("Choose 1 to 19 sprint tasks.");
        return backlog(c).stream()
                .filter(t -> t.getStatus().getCategory() != BoardColumnCategory.DONE)
                .sorted(Comparator.comparing(Task::getPriority).thenComparingLong(Task::getBacklogRank).thenComparing(Task::getId))
                .limit(count).map(Task::getId).toList();
    }
    SprintResponse sprint(AiToolContext c, Long id) {
        if (!sprintRows.findProjectId(id).filter(c.projectId()::equals).isPresent()) throw missing("Sprint");
        return sprints.get(c.user(), id);
    }
    MilestoneResponse milestone(AiToolContext c, Long id) {
        if (!milestoneRows.findProjectIdById(id).filter(c.projectId()::equals).isPresent()) throw missing("Milestone");
        return milestones.get(c.user(), id);
    }
    String deletedMilestone(AiToolContext c, Long id) {
        return milestoneRows.findDeletedName(c.projectId(), id).orElseThrow(() -> missing("Milestone"));
    }
    String deletedTask(AiToolContext c, Long id) {
        return tasks.findDeletedLabel(c.projectId(), id).orElseThrow(() -> missing("Task"));
    }
    List<ProjectBoardColumnResponse> columns(AiToolContext c) { return board.get(c.user(), c.projectId()).columns(); }
    ProjectBoardColumnResponse column(AiToolContext c, Long id) {
        return columns(c).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> missing("Column"));
    }
    ProjectMember member(AiToolContext c, Long id) {
        return members.findWithRolesByProjectIdAndUserId(c.projectId(), id).orElseThrow(() -> missing("Project member"));
    }
    boolean isMember(AiToolContext c, Long id) {
        return members.findWithRolesByProjectIdAndUserId(c.projectId(), id).isPresent();
    }
    String workspaceMember(AiToolContext c, Long id) {
        return workspaceMembers.findByWorkspaceIdAndUserId(c.access().project().getWorkspace().getId(), id)
                .map(m -> AuditTarget.displayName(m.getUser())).orElseThrow(() -> missing("Workspace member"));
    }
    TimeEntryResponse entry(AiToolContext c, Long taskId, Long entryId) {
        task(c, taskId);
        return time.mine(c.user(), taskId, true).stream().filter(x -> x.id().equals(entryId))
                .findFirst().orElseThrow(() -> missing("Time entry"));
    }
    AllocationResponse allocation(AiToolContext c, Long id) {
        return allocations.list(c.user(), c.projectId()).people().stream().flatMap(x -> x.allocations().stream())
                .filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> missing("Allocation"));
    }
    RetroResponse retro(AiToolContext c, Long id) {
        // Bound before invoking a service that accepts a bare ID, even if caller can see other projects.
        if (retroRows.findProjectIdById(id).filter(c.projectId()::equals).isEmpty()) throw missing("Retrospective");
        return retros.get(c.user(), id);
    }
    List<Long> columnOccupants(AiToolContext c, Long id) {
        return tasks.findAllInColumnForDeletion(c.projectId(), id).stream().map(Task::getId).sorted().toList();
    }
    List<String> children(AiToolContext c, Long id) {
        task(c,id);
        return tasks.findByParentIdOrderByIdAsc(id).stream().map(t->t.getKey()+" "+t.getTitle()).toList();
    }
    List<Long> assignedTasks(AiToolContext c, Long userId) {
        return tasks.findForClosure(c.projectId()).stream()
                .filter(t -> t.getAssignees().stream().anyMatch(u -> u.getId().equals(userId)))
                .map(Task::getId).sorted().toList();
    }
    List<String> projectWork(AiToolContext c) {
        return tasks.findForClosure(c.projectId()).stream()
                .map(t -> t.getId()+":"+t.getStatus().getCategory()+":"+t.isClosedAsWontDo()).toList();
    }
    long openTaskCount(AiToolContext c) {
        return tasks.findForClosure(c.projectId()).stream()
                .filter(t -> t.getStatus().getCategory() != BoardColumnCategory.DONE
                        && !t.isClosedAsWontDo()).count();
    }
    InsightSource project(AiToolContext c, String label) { return sources.project(c, SourceType.PROJECT, label); }
    InsightSource taskSource(AiToolContext c, Task t) { return sources.task(c, t.getId(), t.getKey()+" "+t.getTitle()); }
    InsightSource sprintSource(AiToolContext c, SprintResponse s) { return sources.sprint(c, s.id(), s.name()); }
    InsightSource milestoneSource(AiToolContext c, MilestoneResponse s) { return sources.milestone(c, s.id(), s.name()); }
    static ProposalAction.Applied applied(InsightSource source) { return new ProposalAction.Applied(source, null); }
    static Change change(String field, Object before, Object after) { return new Change(field, str(before), str(after)); }
    static String str(Object x) { return x == null ? null : x.toString(); }
    static String ids(Collection<Long> ids) { return ids.stream().sorted().map(String::valueOf).collect(Collectors.joining(",")); }
    static String roles(Collection<? extends Enum<?>> roles) { return roles.stream().map(Enum::name).sorted().collect(Collectors.joining(", ")); }
    /**
     * Leaves out the fields that would keep their value: an item that changes nothing has no changes left,
     * and ProposalService refuses it ("… already has these values.") like the task write tools (PMP-200).
     */
    static DescribedItem described(String label, String subject, Map<String,String> expected, InsightSource source,
                                   String confirmation, Change... changes) {
        List<Change> real = Arrays.stream(changes).filter(x -> !Objects.equals(x.current(), x.proposed())).toList();
        return new DescribedItem(new PreviewItem(label, real),
                new DescribedItem.Expected(subject, expected), source, confirmation);
    }
    static Map<String,String> facts(Object... pairs) {
        Map<String,String> result = new LinkedHashMap<>();
        for (int i=0; i<pairs.length; i+=2) result.put((String)pairs[i], str(pairs[i+1]));
        return result;
    }
    static DescribedItem creation(String label, InsightSource source, Change... changes) {
        return described(label, null, Map.of(), source, null, changes);
    }
    static DescribedItem withInputs(DescribedItem item, List<InputField> inputs) {
        return new DescribedItem(new PreviewItem(item.preview().label(), item.preview().changes(), inputs),
                item.expected(), item.source(), item.confirmationText());
    }
    static InputField select(String name, String label, List<Choice> choices) {
        return new InputField(name, label, InputKind.SELECT, null, choices);
    }
    static InputField text(String name, String label, int maxLength) {
        return new InputField(name, label, InputKind.TEXT, maxLength, List.of());
    }
    static void single(List<?> items) {
        if (items.size()!=1) throw new BadRequestException("This action must be proposed alone.");
    }
}
