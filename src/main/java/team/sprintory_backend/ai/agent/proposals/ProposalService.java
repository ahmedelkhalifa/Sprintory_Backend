package team.sprintory_backend.ai.agent.proposals;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import team.sprintory_backend.ai.agent.dto.ApplyProposalRequest;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Confirmation;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Preview;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.PreviewItem;
import team.sprintory_backend.ai.agent.dto.ProposalResponse.Result;
import team.sprintory_backend.ai.agent.models.AiProposal;
import team.sprintory_backend.ai.agent.models.ProposalStatus;
import team.sprintory_backend.ai.agent.repositories.AiProposalRepository;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.models.InsightSource;
import team.sprintory_backend.audit.ChangeSource;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.user.models.User;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Creates, applies and cancels the assistant's proposals (docs/ai-docs.md §15). The changes themselves
 * belong to the {@link ProposalAction}s, which call the normal services.
 *
 * <p>Not {@code @Transactional}: creating needs a transaction that is always rolled back, and a refused
 * apply needs a second one to store the reason. Never call it inside another transaction, except
 * {@link #getAll}.
 */
@Service
public class ProposalService {

    private static final int MAX_ITEMS = 20;
    private static final Duration LIFETIME = Duration.ofDays(7);
    private static final int MAX_REASON = 500;

    private final Map<String, ProposalAction<?>> actions;
    private final AiProposalRepository proposals;
    private final ProjectAccess projectAccess;
    private final ProjectRepository projects;
    private final ObjectMapper mapper;
    private final TransactionTemplate transactions;

    /** Two actions with the same type stop the application here. */
    public ProposalService(List<ProposalAction<?>> actions, AiProposalRepository proposals,
                           ProjectAccess projectAccess, ProjectRepository projects, ObjectMapper mapper,
                           PlatformTransactionManager transactionManager) {
        this.actions = actions.stream().collect(Collectors.toMap(ProposalAction::type, Function.identity()));
        this.proposals = proposals;
        this.projectAccess = projectAccess;
        this.projects = projects;
        this.mapper = mapper;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /**
     * Stores a proposal and changes nothing else (§15.5). Wrong input fails here with the service's own
     * exception. The caller has already checked that the user is a project member.
     */
    public <I> ProposalResponse create(AiToolContext context, ProposalAction<I> action, List<I> items) {
        if (items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new BadRequestException("A proposal needs 1 to " + MAX_ITEMS + " items.");
        }
        items = action.prepare(context, List.copyOf(items));
        if (items.isEmpty() || items.size() > MAX_ITEMS) throw new BadRequestException("Invalid proposal batch.");
        Set<ConfirmationType> needed = EnumSet.noneOf(ConfirmationType.class);
        List<DescribedItem> described = dryRun(context, action, items, needed);
        String confirmationText = described.get(0).confirmationText();
        Instant now = Instant.now();
        AiProposal proposal = proposals.save(AiProposal.builder()
                .projectId(context.projectId())
                .userId(context.user().getId())
                .status(ProposalStatus.PENDING)
                .actionType(action.type())
                .parameters(mapper.writeValueAsString(Map.of("items", items)))
                .preview(mapper.writeValueAsString(new Preview(action.summary(described),
                        described.stream().map(DescribedItem::preview).toList())))
                .expectedValues(mapper.writeValueAsString(described.stream().map(DescribedItem::expected).toList()))
                .destructive(confirmationText != null)
                .confirmationText(confirmationText)
                .confirmations(mapper.writeValueAsString(needed.stream()
                        .map(type -> new Confirmation(type, type.message())).toList()))
                .sources(mapper.writeValueAsString(described.stream().map(DescribedItem::source)
                        .filter(Objects::nonNull).distinct().toList()))
                .createdAt(now)
                .expiresAt(now.plus(LIFETIME))
                .build());
        context.run().addProposal(proposal.getId());
        return response(proposal);
    }

    public ProposalResponse get(User user, Long projectId, UUID proposalId) {
        projectAccess.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        return response(proposals.findByIdAndProjectIdAndUserId(proposalId, projectId, user.getId())
                .orElseThrow(ProposalService::notFound));
    }

    /**
     * The user's own proposals among these ids, oldest first, in one query. The chat calls it inside its
     * transaction, after checking access: that is fine here, because it only reads and opens none of its own.
     */
    public List<ProposalResponse> getAll(User user, Long projectId, Collection<UUID> proposalIds) {
        return proposals.findByIdInAndProjectIdAndUserIdOrderByCreatedAt(proposalIds, projectId, user.getId())
                .stream().map(this::response).toList();
    }

    /**
     * Applies the ticked items, all or none (§15.2). A refusal is stored as FAILED and returned like any other
     * final state. A missing confirmation, wrong typed text or an unexpected error leaves it PENDING.
     */
    public ProposalResponse apply(User user, Long projectId, UUID proposalId, ApplyProposalRequest request) {
        try {
            return transactions.execute(status -> applyLocked(user, projectId, proposalId, request));
        } catch (ProposalRefusedException e) {
            // Everything was rolled back, so the reason needs a transaction of its own.
            return transactions.execute(status -> fail(user, projectId, proposalId, e.getMessage()));
        }
    }

    /** Changes no project data, so it also works in a read-only project. */
    public ProposalResponse cancel(User user, Long projectId, UUID proposalId) {
        return transactions.execute(status -> {
            projectAccess.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
            AiProposal proposal = lock(user, projectId, proposalId);
            if (proposal.getStatus() == ProposalStatus.PENDING) {
                proposal.setStatus(isExpired(proposal) ? ProposalStatus.EXPIRED : ProposalStatus.CANCELLED);
            }
            return response(proposal);
        });
    }

    /** Reads and apply check the time themselves, so this only tidies the stored status. */
    @Scheduled(cron = "0 0 4 * * *")
    public void expireOld() {
        transactions.executeWithoutResult(status -> proposals.expire(Instant.now()));
    }

    private ProposalResponse applyLocked(User user, Long projectId, UUID proposalId, ApplyProposalRequest request) {
        ProjectAccessResult access = projectAccess.requireMember(projectId, user, ProjectPermission.VIEW_WORK);
        // Project first: removing a member locks it and then deletes their proposals.
        projects.lockById(projectId);
        AiProposal proposal = lock(user, projectId, proposalId);
        if (proposal.getStatus() != ProposalStatus.PENDING) {
            return response(proposal);
        }
        if (isExpired(proposal)) {
            proposal.setStatus(ProposalStatus.EXPIRED);
            return response(proposal);
        }
        requireTypedText(proposal, request.confirmationText());
        Set<Integer> selected = selected(proposal, request.items());
        ProposalAction<?> action = actions.get(proposal.getActionType());
        if (action == null) throw new BadRequestException("This action is no longer available.");
        if (action.allItemsRequired() && selected.size() != preview(proposal).items().size()) {
            throw new BadRequestException("Apply every item in this management proposal together.");
        }

        Map<String, String> inputs = validateInputs(proposal, request.inputs());
        AiToolContext context = new AiToolContext(user, access, new AgentRun());
        List<Result> results = new ArrayList<>();
        try {
            if (!action.permitsClosedProject()) projectAccess.requireWritable(access);
            ChangeSource.ASSISTANT.during(() -> results.addAll(
                    applySelected(context, actions.get(proposal.getActionType()), proposal, selected,
                            request.confirmations(), inputs)));
        } catch (RuntimeException e) {
            if (!ProposalRefusedException.isRefusal(e)) throw e;
            throw new ProposalRefusedException(e instanceof AccessDeniedException
                    ? "You no longer have permission." : e.getMessage());
        }
        proposal.setStatus(ProposalStatus.APPLIED);
        proposal.setResults(mapper.writeValueAsString(results));
        // Explicit save: a service may have cleared the persistence context, which detaches the proposal.
        return response(proposals.save(proposal));
    }

    private ProposalResponse fail(User user, Long projectId, UUID proposalId, String reason) {
        AiProposal proposal = lock(user, projectId, proposalId);
        if (proposal.getStatus() == ProposalStatus.PENDING) {
            proposal.setStatus(ProposalStatus.FAILED);
            proposal.setFailureReason(reason.length() <= MAX_REASON ? reason : reason.substring(0, MAX_REASON));
        }
        return response(proposal);
    }

    /**
     * Runs the real change in a transaction that is always rolled back, so wrong values are found by the rules
     * that already exist. Each confirmation a service asks for is added to {@code needed} and the run repeats.
     * An incomplete single-item card instead records the permitted inputs; it is validated at Apply.
     */
    private <I> List<DescribedItem> dryRun(AiToolContext context, ProposalAction<I> action, List<I> items,
                                           Set<ConfirmationType> needed) {
        while (true) {
            try {
                return transactions.execute(status -> {
                    projects.lockById(context.projectId());
                    List<DescribedItem> described = new ArrayList<>();
                    Set<String> changed = new HashSet<>();
                    for (int i = 0; i < items.size(); i++) {
                        DescribedItem item = describeNew(context, action, items, i);
                        // Two edits of one task: the last would silently win. New subtasks have no values.
                        if (!item.expected().values().isEmpty() && !changed.add(item.expected().subject())) {
                            throw new BadRequestException(item.expected().subject()
                                    + " is in this proposal twice. Put all its changes in one item.");
                        }
                        described.add(item);
                    }
                    boolean awaitingInput = described.stream().anyMatch(d -> !d.preview().inputs().isEmpty());
                    if (awaitingInput) {
                        // No guessed input or trial mutation. The ordinary service validates the completed
                        // request at Apply, and its normal confirmation errors keep the draft pending.
                        if (items.size() != 1) throw new BadRequestException("Complete this card on its own.");
                        needed.addAll(action.draftConfirmations(context, items.get(0)));
                    } else {
                        for (int i = 0; i < items.size(); i++) {
                            applyItem(context, action, items, i, described.get(i).preview().label(), needed);
                        }
                    }
                    status.setRollbackOnly();
                    return described;
                });
            } catch (RuntimeException e) {
                ConfirmationType type = ConfirmationType.requiredBy(e);
                if (type == null || !needed.add(type)) throw e;
            }
        }
    }

    private static <I> DescribedItem describeNew(AiToolContext context, ProposalAction<I> action, List<I> items,
                                                 int index) {
        try {
            DescribedItem item = action.describe(context, items.get(index));
            if (item.confirmationText() != null && items.size() > 1) {
                throw new BadRequestException("This action can be proposed for one item at a time only.");
            }
            if (item.preview().changes().isEmpty()) {
                throw new BadRequestException(item.expected().subject() + " already has these values.");
            }
            return item;
        } catch (RuntimeException e) {
            throw named(e, items.size(), index, null);
        }
    }

    /** Compares every ticked item with the live data before the first one changes anything. */
    private <I> List<Result> applySelected(AiToolContext context, ProposalAction<I> action, AiProposal proposal,
                                           Set<Integer> selected, Set<ConfirmationType> confirmed,
                                           Map<String, String> inputs) {
        List<I> items = list(mapper.readTree(proposal.getParameters()).get("items"), action.itemType());
        List<DescribedItem.Expected> expected = list(mapper.readTree(proposal.getExpectedValues()),
                DescribedItem.Expected.class);
        List<PreviewItem> preview = preview(proposal).items();

        for (int i : selected) {
            requireUnchanged(context, action, items.get(i), expected.get(i));
        }
        List<Result> results = new ArrayList<>();
        for (int i : selected) {
            I item = action.resolveInputs(items.get(i), inputs);
            ProposalAction.Applied applied;
            try {
                applied = action.apply(context, item, confirmed);
            } catch (RuntimeException e) {
                throw named(e, items.size(), i, preview.get(i).label());
            }
            results.add(new Result(i, applied.source(), applied.warning(), inputs));
        }
        return results;
    }

    private static <I> void requireUnchanged(AiToolContext context, ProposalAction<I> action, I item,
                                             DescribedItem.Expected expected) {
        if (expected.subject() == null) return;
        boolean unchanged;
        try {
            unchanged = action.describe(context, item).expected().equals(expected);
        } catch (ResourceNotFoundException e) {
            unchanged = false;
        }
        if (!unchanged) {
            throw new ProposalRefusedException(expected.subject()
                    + " changed since this proposal. Ask the assistant again.");
        }
    }

    private static <I> ProposalAction.Applied applyItem(AiToolContext context, ProposalAction<I> action,
                                                        List<I> items, int index, String label,
                                                        Set<ConfirmationType> confirmed) {
        try {
            return action.apply(context, items.get(index), confirmed);
        } catch (RuntimeException e) {
            throw named(e, items.size(), index, label);
        }
    }

    /**
     * In a batch, a refusal says which item it is about. Everything else keeps the service's own exception:
     * a single item its normal API error, a missing confirmation its 409, a missing permission its 403.
     */
    private static RuntimeException named(RuntimeException e, int items, int index, String label) {
        if (items == 1 || e instanceof AccessDeniedException || !ProposalRefusedException.isRefusal(e)) return e;
        return new ProposalRefusedException("Item " + (index + 1) + (label == null ? "" : " (" + label + ")")
                + ": " + e.getMessage());
    }

    private static void requireTypedText(AiProposal proposal, String typed) {
        String text = proposal.getConfirmationText();
        if (text != null && (typed == null || !typed.strip().equalsIgnoreCase(text.strip()))) {
            throw new BadRequestException("Type " + text + " to confirm.");
        }
    }

    /** The ticked positions in order; all of them when the request names none. */
    private Set<Integer> selected(AiProposal proposal, List<Integer> ticked) {
        int count = preview(proposal).items().size();
        if (ticked == null) {
            return IntStream.range(0, count).boxed().collect(Collectors.toCollection(TreeSet::new));
        }
        if (ticked.isEmpty() || ticked.stream().anyMatch(i -> i == null || i < 0 || i >= count)) {
            throw new BadRequestException("Choose at least one item of this proposal.");
        }
        return new TreeSet<>(ticked);
    }

    /** The immutable preview is the allowlist. Reject missing/extra or invalid card inputs before any write. */
    private Map<String, String> validateInputs(AiProposal proposal, Map<String, String> supplied) {
        var fields = preview(proposal).items().stream().flatMap(item -> item.inputs().stream()).toList();
        Set<String> names = fields.stream().map(ProposalResponse.InputField::name).collect(Collectors.toSet());
        if (!names.equals(supplied.keySet())) throw new BadRequestException("Complete the required card inputs.");
        Map<String, String> values = new java.util.LinkedHashMap<>();
        for (var field : fields) {
            String raw = supplied.get(field.name());
            if (raw == null || raw.isBlank()) throw new BadRequestException(field.label() + " is required.");
            String value = raw.strip();
            if (field.kind() == ProposalResponse.InputKind.SELECT
                    && field.choices().stream().noneMatch(choice -> choice.value().equals(value))) {
                throw new BadRequestException("Choose a valid " + field.label() + ".");
            }
            if (field.maxLength() != null && value.length() > field.maxLength()) {
                throw new BadRequestException(field.label() + " is too long.");
            }
            values.put(field.name(), value);
        }
        return Map.copyOf(values);
    }

    private AiProposal lock(User user, Long projectId, UUID proposalId) {
        return proposals.lockByIdAndProjectIdAndUserId(proposalId, projectId, user.getId())
                .orElseThrow(ProposalService::notFound);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Proposal not found.");
    }

    private static boolean isExpired(AiProposal proposal) {
        return !Instant.now().isBefore(proposal.getExpiresAt());
    }

    /** A pending proposal past its time is shown as expired before the nightly job stores it. */
    private ProposalResponse response(AiProposal p) {
        ProposalStatus status = p.getStatus() == ProposalStatus.PENDING && isExpired(p)
                ? ProposalStatus.EXPIRED : p.getStatus();
        return new ProposalResponse(p.getId(), p.getProjectId(), status, p.getActionType(),
                mapper.readValue(p.getParameters(), new TypeReference<Map<String, Object>>() { }), preview(p),
                p.isDestructive(), p.getConfirmationText(),
                list(mapper.readTree(p.getConfirmations()), Confirmation.class),
                list(mapper.readTree(p.getSources()), InsightSource.class), p.getFailureReason(),
                list(mapper.readTree(p.getResults()), Result.class), p.getCreatedAt(), p.getExpiresAt(),
                actions.containsKey(p.getActionType()) && actions.get(p.getActionType()).allItemsRequired());
    }

    private Preview preview(AiProposal proposal) {
        return mapper.readValue(proposal.getPreview(), Preview.class);
    }

    private <T> List<T> list(JsonNode array, Class<T> type) {
        List<T> values = new ArrayList<>();
        for (JsonNode node : array) values.add(mapper.treeToValue(node, type));
        return values;
    }
}
