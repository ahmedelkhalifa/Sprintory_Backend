package team.sprintory_backend.ai.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import team.sprintory_backend.ai.agent.exceptions.AiException;
import team.sprintory_backend.ai.agent.services.AssistantSettingsService;
import team.sprintory_backend.ai.chat.services.AssistantTransactions;
import team.sprintory_backend.ai.dto.PriorityOrderResponse;
import team.sprintory_backend.ai.dto.PriorityOrderResponse.Fallback;
import team.sprintory_backend.ai.dto.PriorityOrderResponse.Row;
import team.sprintory_backend.ai.dto.PriorityOrderResponse.Source;
import team.sprintory_backend.ai.engine.PriorityRule;
import team.sprintory_backend.ai.engine.PriorityRule.ScoredTask;
import team.sprintory_backend.ai.engine.TaskFacts;
import team.sprintory_backend.ai.engine.TaskFacts.TaskRef;
import team.sprintory_backend.ai.models.PriorityOrder;
import team.sprintory_backend.ai.repositories.PriorityOrderRepository;
import team.sprintory_backend.ai.repositories.TaskFactsRepository;
import team.sprintory_backend.ai.services.PriorityOrderModel.Choice;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.security.auth.services.OpaqueTokens;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The AI order of the top open tasks (docs/ai-docs.md §12.12): the scored list of {@link PriorityRule},
 * re-ordered by one tool-free model call that also reads titles and descriptions. The order is stored and
 * reused while the facts sent are unchanged; every refusal or failure answers the score order instead.
 * The database is only touched through {@link AssistantTransactions}, never across the model call.
 */
@Service
public class PriorityOrderService {

    static final int TOP = 30;
    private static final int MAX_DESCRIPTION = 300;
    private static final int MAX_LINKED = 10;
    /** Raise with a change to {@code PriorityOrderModel.RULES} or {@link Input}, so stored orders are made again. */
    private static final String ORDER_VERSION = "order-v1";

    /** What the model gets for one task. */
    record Input(long taskId, String key, String title, String description, TaskType type, String status,
                 TaskPriority priority, LocalDate startDate, LocalDate dueDate, List<String> assignees,
                 List<String> blockedBy, List<String> waitingForIt, String milestone, String sprint, int score) { }

    private record Prepared(LocalDate today, long workspaceId, List<ScoredTask> top,
                            Map<Long, List<String>> assignees, List<Input> inputs, String fingerprint,
                            Fallback fallback, List<Choice> stored, Instant storedAt) { }

    private record Made(List<Choice> choices, Instant at) { }

    private final AssistantTransactions tx;
    private final ProjectAccess access;
    private final PriorityRule priorityRule;
    private final InsightContextLoader contexts;
    private final TaskFactsRepository taskFacts;
    private final PriorityOrderRepository orders;
    private final AssistantSettingsService settings;
    private final PriorityOrderModel model;
    private final RichTextParser richText;
    private final ObjectMapper json;
    /** One model call per scope and facts at a time; a second page load waits for the first. */
    private final Map<String, CompletableFuture<Optional<Made>>> running = new ConcurrentHashMap<>();

    public PriorityOrderService(AssistantTransactions tx, ProjectAccess access, PriorityRule priorityRule,
                                InsightContextLoader contexts, TaskFactsRepository taskFacts,
                                PriorityOrderRepository orders, AssistantSettingsService settings,
                                PriorityOrderModel model, RichTextParser richText, ObjectMapper json) {
        this.tx = tx;
        this.access = access;
        this.priorityRule = priorityRule;
        this.contexts = contexts;
        this.taskFacts = taskFacts;
        this.orders = orders;
        this.settings = settings;
        this.model = model;
        this.richText = richText;
        this.json = json;
    }

    /** @param mine only the caller's own tasks (assigned to them) */
    public PriorityOrderResponse order(User user, long projectId, boolean mine) {
        Long scopeUser = mine ? user.getId() : null;
        Prepared prepared = tx.read(() -> prepare(user, projectId, scopeUser));
        if (prepared.top().isEmpty() || prepared.fallback() != null) return scoreOrder(prepared, prepared.fallback());
        if (prepared.stored() != null) return aiOrder(prepared, prepared.stored(), prepared.storedAt());

        List<Long> ids = prepared.top().stream().map(s -> s.task().id()).toList();
        Optional<Made> made = once(projectId + ":" + scopeUser + ":" + prepared.fingerprint(), () ->
                model.order(prepared.today(), prepared.inputs(), ids, prepared.workspaceId(), projectId, user.getId())
                        .map(choices -> {
                            Made result = new Made(choices, Instant.now());
                            save(projectId, scopeUser, prepared.fingerprint(), result);
                            return result;
                        }));
        return made.map(m -> aiOrder(prepared, m.choices(), m.at()))
                .orElseGet(() -> scoreOrder(prepared, Fallback.FAILED));
    }

    private Prepared prepare(User user, long projectId, Long scopeUser) {
        var caller = access.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        Project project = caller.project();
        Workspace workspace = project.getWorkspace();
        LocalDate today = LocalDate.now();
        if (project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            return new Prepared(today, workspace.getId(), List.of(), Map.of(), List.of(), null, null, null, null);
        }
        var context = contexts.load(user, project, today);
        List<ScoredTask> scored = priorityRule.score(context);
        if (scopeUser != null) {
            Set<Long> own = taskFacts.findAssignedTo(projectId, scopeUser);
            scored = scored.stream().filter(s -> own.contains(s.task().id())).toList();
        }
        List<ScoredTask> top = scored.stream().limit(TOP).toList();
        List<Long> ids = top.stream().map(s -> s.task().id()).toList();

        Map<Long, List<String>> assignees = taskFacts.findAssignees(ids).stream().collect(Collectors.groupingBy(
                TaskFactsRepository.Assignee::getTaskId,
                Collectors.mapping(a -> a.getFirstName() + " " + a.getLastName(), Collectors.toList())));
        Map<Long, TaskFactsRepository.TaskDetails> details = taskFacts.findDetails(ids).stream()
                .collect(Collectors.toMap(TaskFactsRepository.TaskDetails::getId, Function.identity()));
        Long activeSprint = context.activeSprint() == null ? null : context.activeSprint().id();
        List<Input> inputs = top.stream().map(s -> input(s, details.get(s.task().id()),
                assignees.getOrDefault(s.task().id(), List.of()), activeSprint)).toList();
        String fingerprint = OpaqueTokens.hash(ORDER_VERSION + json.writeValueAsString(inputs));

        Fallback fallback = null;
        List<Choice> stored = null;
        Instant storedAt = null;
        if (!workspace.isAiEnabled()) {
            fallback = Fallback.AI_OFF;
        } else {
            PriorityOrder saved = orders.findByProjectIdAndUserId(projectId, scopeUser)
                    .filter(o -> o.getFingerprint().equals(fingerprint)).orElse(null);
            if (saved != null) {
                stored = List.of(json.readValue(saved.getItems(), Choice[].class));
                storedAt = saved.getCreatedAt();
            } else if (!top.isEmpty()) {
                fallback = refusal(workspace);
            }
        }
        return new Prepared(today, workspace.getId(), top, assignees, inputs, fingerprint, fallback, stored, storedAt);
    }

    /** Why a new order cannot be made now; null when it can. */
    private Fallback refusal(Workspace workspace) {
        if (!settings.available()) return Fallback.UNAVAILABLE;
        try {
            settings.requireBudget(workspace);
            return null;
        } catch (AiException e) {
            return Fallback.BUDGET;
        }
    }

    private Input input(ScoredTask scored, TaskFactsRepository.TaskDetails details, List<String> assignees,
                        Long activeSprint) {
        TaskFacts task = scored.task();
        String description = details == null ? null : richText.plainTextOf(details.getDescription());
        if (description != null) {
            description = description.replaceAll("\\s+", " ").strip();
            if (description.length() > MAX_DESCRIPTION) description = description.substring(0, MAX_DESCRIPTION) + "…";
        }
        String sprint = task.sprintId() == null ? "backlog"
                : task.sprintId().equals(activeSprint) ? "active sprint" : "planned sprint";
        String milestone = task.milestone() == null ? null
                : task.milestone().name() + " (target " + task.milestone().targetDate() + ")";
        return new Input(task.id(), task.key(), task.title(), description, task.type(), task.statusName(),
                task.priority(), details == null ? null : details.getStartDate(), task.dueDate(), assignees,
                task.blockers().stream().map(TaskRef::key).toList(),
                task.blocks().stream().limit(MAX_LINKED).map(TaskRef::key).toList(), milestone, sprint, scored.score());
    }

    private Optional<Made> once(String key, Supplier<Optional<Made>> call) {
        CompletableFuture<Optional<Made>> mine = new CompletableFuture<>();
        CompletableFuture<Optional<Made>> other = running.putIfAbsent(key, mine);
        if (other != null) return other.join();
        try {
            Optional<Made> result = call.get();
            mine.complete(result);
            return result;
        } catch (RuntimeException e) {
            mine.complete(Optional.empty());
            throw e;
        } finally {
            running.remove(key, mine);
        }
    }

    private void save(long projectId, Long scopeUser, String fingerprint, Made made) {
        try {
            tx.write(() -> {
                PriorityOrder order = orders.findByProjectIdAndUserId(projectId, scopeUser)
                        .orElseGet(() -> new PriorityOrder(projectId, scopeUser));
                order.replace(fingerprint, json.writeValueAsString(made.choices()), made.at());
                orders.save(order);
            });
        } catch (DataIntegrityViolationException e) {
            // The member left meanwhile, or another instance saved this scope first: the order is still shown.
        }
    }

    private PriorityOrderResponse scoreOrder(Prepared prepared, Fallback fallback) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < prepared.top().size(); i++) {
            rows.add(row(i + 1, i + 1, prepared.top().get(i), prepared.assignees(), null, null));
        }
        return new PriorityOrderResponse(Source.SCORE, fallback, null, prepared.today(), rows);
    }

    private PriorityOrderResponse aiOrder(Prepared prepared, List<Choice> choices, Instant at) {
        Map<Long, Integer> scorePositions = new HashMap<>();
        Map<Long, ScoredTask> byId = new HashMap<>();
        Map<String, TaskFacts> byKey = new HashMap<>();
        for (int i = 0; i < prepared.top().size(); i++) {
            ScoredTask scored = prepared.top().get(i);
            scorePositions.put(scored.task().id(), i + 1);
            byId.put(scored.task().id(), scored);
            byKey.put(scored.task().key(), scored.task());
        }
        List<Row> rows = new ArrayList<>();
        for (Choice choice : blockersFirst(choices, byId)) {
            ScoredTask scored = byId.get(choice.taskId());
            rows.add(row(rows.size() + 1, scorePositions.get(choice.taskId()), scored, prepared.assignees(),
                    choice.reason(), assumedBlocker(scored.task(), byKey.get(choice.assumedBlocker()))));
        }
        return new PriorityOrderResponse(Source.AI, null, at, prepared.today(), rows);
    }

    /**
     * The model's order, except that a task never comes before a listed open blocker: it waits until all of
     * them are placed. The model is told so, but its reply is not trusted for it.
     */
    static List<Choice> blockersFirst(List<Choice> choices, Map<Long, ScoredTask> byId) {
        List<Choice> waiting = new ArrayList<>(choices);
        List<Choice> result = new ArrayList<>();
        Set<Long> placed = new HashSet<>();
        while (!waiting.isEmpty()) {
            Choice next = waiting.stream().filter(c -> byId.get(c.taskId()).task().blockers().stream()
                            .allMatch(b -> placed.contains(b.id()) || !byId.containsKey(b.id())))
                    .findFirst().orElse(waiting.get(0));
            waiting.remove(next);
            placed.add(next.taskId());
            result.add(next);
        }
        return result;
    }

    /** Only another listed task that is not linked either way already: a link it would add must be new. */
    private static TaskRef assumedBlocker(TaskFacts task, TaskFacts blocker) {
        if (blocker == null || blocker.id() == task.id()) return null;
        boolean linked = task.blockers().stream().anyMatch(t -> t.id() == blocker.id())
                || task.blocks().stream().anyMatch(t -> t.id() == blocker.id())
                || blocker.blocks().stream().anyMatch(t -> t.id() == task.id());
        return linked ? null : new TaskRef(blocker.id(), blocker.key(), blocker.title());
    }

    private static Row row(int position, int scorePosition, ScoredTask scored, Map<Long, List<String>> assignees,
                           String reason, TaskRef assumedBlocker) {
        TaskFacts task = scored.task();
        return new Row(position, scorePosition, task.id(), task.key(), task.title(), task.statusName(),
                assignees.getOrDefault(task.id(), List.of()), task.dueDate(), scored.score(), task.priority(),
                scored.suggested(), !task.blockers().isEmpty(), scored.hint(), reason, assumedBlocker);
    }
}
