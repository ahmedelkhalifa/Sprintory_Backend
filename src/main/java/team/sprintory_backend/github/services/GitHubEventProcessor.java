package team.sprintory_backend.github.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriUtils;
import team.sprintory_backend.github.models.DeliveryStatus;
import team.sprintory_backend.github.models.GitHubLink;
import team.sprintory_backend.github.models.GitHubLinkType;
import team.sprintory_backend.github.models.GitHubRepositoryConnection;
import team.sprintory_backend.github.models.GitHubWebhookDelivery;
import team.sprintory_backend.github.models.PullRequestState;
import team.sprintory_backend.github.repositories.GitHubLinkRepository;
import team.sprintory_backend.github.repositories.GitHubRepositoryConnectionRepository;
import team.sprintory_backend.github.repositories.GitHubWebhookDeliveryRepository;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.services.TaskApiService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Processes one stored webhook delivery (R28, docs/integrations-docs.md §4.2–4.5): links the task
 * keys it mentions in every project that has its repository actively connected, and moves tasks
 * of a merged pull request to Done. One transaction per delivery, called by
 * {@link GitHubDeliveryWorker}; an exception rolls it back and the worker counts a failed attempt.
 *
 * <p>Payload fields are read defensively: anything missing gives null, never an exception, so an
 * unexpected payload links nothing instead of failing five times.
 */
@Service
@RequiredArgsConstructor
public class GitHubEventProcessor {

    /** The pull request actions that change a link; edits, pushes to the PR and reviews do not. */
    private static final Set<String> PULL_REQUEST_ACTIONS = Set.of("opened", "reopened", "closed");
    /** A push's {@code ref} for a branch; tags start with {@code refs/tags/}. */
    private static final String BRANCH_REF = "refs/heads/";

    private final GitHubWebhookDeliveryRepository deliveries;
    private final GitHubRepositoryConnectionRepository connections;
    private final GitHubLinkRepository links;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final TaskApiService taskApi;
    private final ObjectMapper mapper;

    @Transactional
    public void process(Long deliveryId) {
        GitHubWebhookDelivery delivery = deliveries.findById(deliveryId).orElse(null);
        if (delivery == null || delivery.getStatus() != DeliveryStatus.PENDING) {
            return;
        }
        delivery.finish(handle(delivery), Instant.now());
    }

    /** PROCESSED when at least one active connection of a writable project was concerned, else IGNORED. */
    private DeliveryStatus handle(GitHubWebhookDelivery delivery) {
        JsonNode root = mapper.readTree(delivery.getPayload());
        JsonNode repository = root.path("repository");
        boolean concerned = false;
        for (GitHubRepositoryConnection connection : connections.findActiveByRepository(repository.path("id").asLong(0L))) {
            if (!lockIfWritable(connection.getProject())) {
                continue; // criterion 11: completed or archived project, or archived workspace
            }
            concerned = true;
            switch (delivery.getEvent()) {
                case "create" -> branchCreated(connection, root, repository);
                case "push" -> pushed(connection, root);
                case "pull_request" -> pullRequest(connection, root);
                default -> { }
            }
        }
        return concerned ? DeliveryStatus.PROCESSED : DeliveryStatus.IGNORED;
    }

    /**
     * Takes the project row lock, so the tasks are read after any running move finishes, then reads
     * the lifecycle from the database (not the entity loaded before the lock).
     */
    private boolean lockIfWritable(Project project) {
        if (project.getWorkspace().isArchived()) {
            return false;
        }
        projects.lockById(project.getId());
        return projects.findLifecycleState(project.getId()).orElse(null) == ProjectLifecycleState.ACTIVE;
    }

    /** {@code create} with {@code ref_type: branch}: the branch name. Tags are ignored. */
    private void branchCreated(GitHubRepositoryConnection connection, JsonNode root, JsonNode repository) {
        String branch = text(root.path("ref"));
        String repositoryUrl = text(repository.path("html_url"));
        if (!"branch".equals(text(root.path("ref_type"))) || branch == null || repositoryUrl == null) {
            return;
        }
        String externalId = connection.getGithubRepositoryId() + ":" + branch;
        String url = repositoryUrl + "/tree/" + UriUtils.encodePath(branch, StandardCharsets.UTF_8);
        String author = text(root.path("sender").path("login"));
        Instant now = Instant.now();
        for (Task task : mentionedTasks(connection, branch)) {
            upsert(task, connection, GitHubLinkType.BRANCH, externalId, branch, author, url, null, null, now, now);
        }
    }

    /**
     * {@code push}: every new commit, by its message, and also by the branch name when the project
     * switched that on (§4.3). Commits GitHub marks as not new are skipped, so a merge never links the
     * merged commits to the target branch's tasks again.
     */
    private void pushed(GitHubRepositoryConnection connection, JsonNode root) {
        String ref = text(root.path("ref"));
        String branch = connection.getProject().isGithubBranchCommits() && ref != null && ref.startsWith(BRANCH_REF)
                ? ref.substring(BRANCH_REF.length()) : null; // tags are never branches
        Instant now = Instant.now();
        for (JsonNode commit : root.path("commits")) {
            String sha = text(commit.path("id"));
            String message = text(commit.path("message"));
            String url = text(commit.path("url"));
            if (!commit.path("distinct").asBoolean(true) || sha == null || message == null || url == null) {
                continue;
            }
            String author = firstNonNull(text(commit.path("author").path("username")),
                    text(commit.path("author").path("name")));
            Instant committedAt = instant(text(commit.path("timestamp")), now);
            for (Task task : mentionedTasks(connection, message, branch)) {
                upsert(task, connection, GitHubLinkType.COMMIT, sha, firstLine(message), author, url,
                        null, null, committedAt, now);
            }
        }
    }

    /**
     * {@code pull_request} opened, reopened or closed: updates every existing link of the pull request
     * in this project, adds links for the keys in its title and description, and on a merge moves
     * its tasks to Done (criterion 6).
     */
    private void pullRequest(GitHubRepositoryConnection connection, JsonNode root) {
        JsonNode pr = root.path("pull_request");
        String externalId = text(pr.path("id"));
        String title = text(pr.path("title"));
        String url = text(pr.path("html_url"));
        int number = pr.path("number").asInt(0);
        if (!PULL_REQUEST_ACTIONS.contains(text(root.path("action")))
                || externalId == null || title == null || url == null || number <= 0) {
            return;
        }
        boolean closed = "closed".equals(text(root.path("action")));
        boolean merged = closed && pr.path("merged").asBoolean(false);
        PullRequestState state = merged ? PullRequestState.MERGED
                : closed ? PullRequestState.CLOSED : PullRequestState.OPEN;
        Instant now = Instant.now();
        Instant occurredAt = instant(text(pr.path(merged ? "merged_at" : closed ? "closed_at" : "updated_at")), now);
        String author = text(pr.path("user").path("login"));
        Long projectId = connection.getProject().getId();

        // The project is read through the link's connection, never link.getTask(): a lazy load of
        // a soft-deleted task would fail (Task has @SQLRestriction).
        Set<Long> linkedTaskIds = new LinkedHashSet<>();
        for (GitHubLink link : links.findByTypeAndExternalId(GitHubLinkType.PULL_REQUEST, externalId)) {
            if (link.getConnection().getProject().getId().equals(projectId)) {
                link.update(clip(title, GitHubLink.TITLE_MAX), clip(author, GitHubLink.AUTHOR_MAX), url,
                        state, occurredAt, now);
                linkedTaskIds.add(link.getTask().getId());
            }
        }
        for (Task task : mentionedTasks(connection, title, text(pr.path("body")))) {
            upsert(task, connection, GitHubLinkType.PULL_REQUEST, externalId, title, author, url,
                    number, state, occurredAt, now);
            linkedTaskIds.add(task.getId());
        }

        if (merged && connection.getProject().isGithubAutoMove()) {
            // findAllById leaves out deleted tasks (@SQLRestriction); moveToDoneByGitHub skips the rest.
            // Subtasks first, so a parent named in the same PR no longer counts them as open.
            List<Task> merging = new ArrayList<>(tasks.findAllById(linkedTaskIds));
            merging.sort(Comparator.comparing(task -> task.getParent() == null));
            for (Task task : merging) {
                taskApi.moveToDoneByGitHub(task, number);
            }
        }
    }

    /** The live tasks of the connection's project whose keys the texts mention (criterion 5). */
    private List<Task> mentionedTasks(GitHubRepositoryConnection connection, String... texts) {
        Project project = connection.getProject();
        Set<Integer> numbers = TaskKeyExtractor.taskNumbers(project.getKey(), texts);
        return numbers.isEmpty() ? List.of() : tasks.findByProjectIdAndNumberIn(project.getId(), numbers);
    }

    /** One link per task, type and item: a repeated event updates the link instead of adding one. */
    private void upsert(Task task, GitHubRepositoryConnection connection, GitHubLinkType type, String externalId,
                        String title, String author, String url, Integer prNumber, PullRequestState state,
                        Instant occurredAt, Instant now) {
        if (externalId.length() > GitHubLink.EXTERNAL_ID_MAX || url.length() > GitHubLink.URL_MAX) {
            return; // A branch name or URL longer than GitHub allows; nothing sensible to show.
        }
        String shownTitle = clip(title, GitHubLink.TITLE_MAX);
        String shownAuthor = clip(author, GitHubLink.AUTHOR_MAX);
        links.findByTaskIdAndTypeAndExternalId(task.getId(), type, externalId).ifPresentOrElse(
                link -> link.update(shownTitle, shownAuthor, url, state, occurredAt, now),
                () -> links.save(new GitHubLink(task, connection, type, externalId, shownTitle, shownAuthor,
                        url, prNumber, state, occurredAt, now)));
    }

    /** A string field, or null when it is missing, null or not a string. */
    private static String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        return node.isString() ? node.stringValue() : node.isNumber() ? node.asString() : null;
    }

    private static Instant instant(String isoTime, Instant fallback) {
        if (isoTime == null) {
            return fallback;
        }
        try {
            return OffsetDateTime.parse(isoTime).toInstant();
        } catch (DateTimeParseException e) {
            return fallback;
        }
    }

    private static String firstLine(String message) {
        int end = message.indexOf('\n');
        return (end < 0 ? message : message.substring(0, end)).strip();
    }

    private static String clip(String value, int max) {
        return (value == null || value.length() <= max) ? value : value.substring(0, max);
    }

    private static String firstNonNull(String first, String second) {
        return first != null ? first : second;
    }
}
