package team.sprintory_backend.github.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;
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
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.workspace.models.Workspace;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Links and auto-move from stored deliveries (docs/integrations-docs.md §4.2–4.5). */
class GitHubEventProcessorTest {

    private static final long REPOSITORY_ID = 812345678L;
    private static final Long PROJECT_ID = 3L;

    private GitHubWebhookDeliveryRepository deliveries;
    private GitHubLinkRepository links;
    private ProjectRepository projects;
    private TaskRepository tasks;
    private TaskApiService taskApi;
    private GitHubEventProcessor processor;
    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        deliveries = mock(GitHubWebhookDeliveryRepository.class);
        GitHubRepositoryConnectionRepository connections = mock(GitHubRepositoryConnectionRepository.class);
        links = mock(GitHubLinkRepository.class);
        projects = mock(ProjectRepository.class);
        tasks = mock(TaskRepository.class);
        taskApi = mock(TaskApiService.class);
        processor = new GitHubEventProcessor(deliveries, connections, links, projects, tasks, taskApi,
                JsonMapper.builder().build());

        Workspace workspace = Workspace.builder().id(9L).name("Acme").slug("acme").build();
        project = Project.builder().id(PROJECT_ID).workspace(workspace).name("Sprintory").key("SPR")
                .template(ProjectTemplate.SCRUM).build();
        GitHubRepositoryConnection connection = new GitHubRepositoryConnection(project, REPOSITORY_ID, 1L,
                "ahmed/sprintory-web", null, Instant.now());
        task = Task.builder().id(50L).project(project).number(12).key("SPR-12").title("Login page").build();

        when(connections.findActiveByRepository(REPOSITORY_ID)).thenReturn(List.of(connection));
        when(projects.findLifecycleState(PROJECT_ID)).thenReturn(Optional.of(ProjectLifecycleState.ACTIVE));
        when(tasks.findByProjectIdAndNumberIn(PROJECT_ID, Set.of(12))).thenReturn(List.of(task));
        when(tasks.findAllById(Set.of(50L))).thenReturn(List.of(task));
        when(links.findByTaskIdAndTypeAndExternalId(any(), any(), any())).thenReturn(Optional.empty());
    }

    @Test
    void aPushLinksEachNewCommitByItsFirstLineAndIgnoresOtherProjectsKeys() {
        GitHubWebhookDelivery delivery = delivery("push", """
                {"repository": {"id": 812345678, "html_url": "https://github.com/ahmed/sprintory-web"},
                 "commits": [{"id": "abc123", "distinct": true, "message": "Fix SPR-12 login\\n\\nand MOB-3",
                              "url": "https://github.com/ahmed/sprintory-web/commit/abc123",
                              "timestamp": "2026-12-11T10:20:00+01:00",
                              "author": {"name": "Ahmed", "username": "ahmed-dev"}}]}""");

        processor.process(1L);

        GitHubLink link = savedLink();
        assertEquals(GitHubLinkType.COMMIT, link.getType());
        assertEquals("abc123", link.getExternalId());
        assertEquals("Fix SPR-12 login", link.getTitle());
        assertEquals("ahmed-dev", link.getAuthor());
        assertEquals(Instant.parse("2026-12-11T09:20:00Z"), link.getOccurredAt());
        assertEquals(DeliveryStatus.PROCESSED, delivery.getStatus());
    }

    @Test
    void aCommitWithoutAKeyIsLinkedByItsBranchOnlyWhenTheProjectSwitchedThatOn() {
        String push = """
                {"ref": "refs/heads/SPR-12-login-page", "repository": {"id": 812345678},
                 "commits": [{"id": "def456", "distinct": true, "message": "Fix typo",
                              "url": "https://github.com/ahmed/sprintory-web/commit/def456",
                              "author": {"name": "Ahmed"}}]}""";
        delivery("push", push);
        processor.process(1L);
        verify(links, never()).save(any());

        project.setGithubBranchCommits(true);
        delivery("push", push);
        processor.process(1L);
        GitHubLink link = savedLink();
        assertEquals(task, link.getTask());
        assertEquals("def456", link.getExternalId());
    }

    @Test
    void aMergedPullRequestIsLinkedAsMergedAndMovesItsTasksToDone() {
        delivery("pull_request", mergedPullRequest());

        processor.process(1L);

        GitHubLink link = savedLink();
        assertEquals(GitHubLinkType.PULL_REQUEST, link.getType());
        assertEquals(PullRequestState.MERGED, link.getState());
        assertEquals(7, link.getPrNumber());
        verify(taskApi).moveToDoneByGitHub(task, 7);
    }

    @Test
    void aMergeMovesSubtasksBeforeTasksSoTheyNoLongerHoldTheTaskBack() {
        Task subtask = Task.builder().id(51L).project(project).number(13).key("SPR-13").title("Button")
                .parent(task).build();
        when(tasks.findAllById(Set.of(50L))).thenReturn(List.of(task, subtask));
        delivery("pull_request", mergedPullRequest());

        processor.process(1L);

        InOrder order = inOrder(taskApi);
        order.verify(taskApi).moveToDoneByGitHub(subtask, 7);
        order.verify(taskApi).moveToDoneByGitHub(task, 7);
    }

    @Test
    void withAutoMoveOffAMergeOnlyUpdatesTheLink() {
        project.setGithubAutoMove(false);
        delivery("pull_request", mergedPullRequest());

        processor.process(1L);

        savedLink();
        verify(taskApi, never()).moveToDoneByGitHub(any(), anyInt());
    }

    @Test
    void eventsForACompletedProjectAreIgnoredAfterTheLock() {
        when(projects.findLifecycleState(PROJECT_ID)).thenReturn(Optional.of(ProjectLifecycleState.COMPLETED));
        GitHubWebhookDelivery delivery = delivery("pull_request", mergedPullRequest());

        processor.process(1L);

        verify(projects).lockById(PROJECT_ID);
        verify(links, never()).save(any());
        verify(taskApi, never()).moveToDoneByGitHub(any(), anyInt());
        assertEquals(DeliveryStatus.IGNORED, delivery.getStatus());
    }

    private static String mergedPullRequest() {
        return """
                {"action": "closed", "repository": {"id": 812345678},
                 "pull_request": {"id": 99001, "number": 7, "title": "SPR-12 login page", "body": null,
                                  "html_url": "https://github.com/ahmed/sprintory-web/pull/7", "merged": true,
                                  "merged_at": "2026-12-11T11:00:00Z", "user": {"login": "ahmed-dev"}}}""";
    }

    private GitHubWebhookDelivery delivery(String event, String payload) {
        GitHubWebhookDelivery delivery = new GitHubWebhookDelivery();
        ReflectionTestUtils.setField(delivery, "id", 1L);
        ReflectionTestUtils.setField(delivery, "event", event);
        ReflectionTestUtils.setField(delivery, "payload", payload);
        ReflectionTestUtils.setField(delivery, "status", DeliveryStatus.PENDING);
        when(deliveries.findById(1L)).thenReturn(Optional.of(delivery));
        return delivery;
    }

    private GitHubLink savedLink() {
        ArgumentCaptor<GitHubLink> saved = ArgumentCaptor.forClass(GitHubLink.class);
        verify(links).save(saved.capture());
        return saved.getValue();
    }
}
