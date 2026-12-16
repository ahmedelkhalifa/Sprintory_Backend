package team.sprintory_backend.github.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.github.dto.AutoMoveRequest;
import team.sprintory_backend.github.dto.ConnectRepositoryRequest;
import team.sprintory_backend.github.dto.GitHubAuthorizeResponse;
import team.sprintory_backend.github.exceptions.GitHubIntegrationException;
import team.sprintory_backend.github.models.GitHubRepositoryConnection;
import team.sprintory_backend.github.repositories.GitHubLinkRepository;
import team.sprintory_backend.github.repositories.GitHubRepositoryConnectionRepository;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.models.Role;
import team.sprintory_backend.workspace.models.Workspace;
import team.sprintory_backend.workspace.models.WorkspaceMember;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Connecting repositories and the GitHub switches (docs/integrations-docs.md §3.2–3.5). */
class GitHubIntegrationServiceTest {

    private static final Long PROJECT_ID = 3L;

    private ProjectAccess access;
    private GitHubRepositoryConnectionRepository connections;
    private GitHubClient github;
    private AuditLogService auditLog;
    private JwtService jwt;
    private GitHubIntegrationService service;
    private User user;
    private Workspace workspace;
    private Project project;

    @BeforeEach
    void setUp() {
        access = mock(ProjectAccess.class);
        connections = mock(GitHubRepositoryConnectionRepository.class);
        github = mock(GitHubClient.class);
        auditLog = mock(AuditLogService.class);
        jwt = new JwtService("a-test-only-secret-of-at-least-32-bytes!", 900_000);
        service = new GitHubIntegrationService(access, connections, mock(GitHubLinkRepository.class),
                mock(TaskRepository.class), github, jwt, auditLog);

        user = User.builder().id(42L).firstName("Ada").lastName("Lovelace").email("ada@example.com").build();
        workspace = Workspace.builder().id(9L).name("Acme").slug("acme").build();
        project = Project.builder().id(PROJECT_ID).workspace(workspace).name("Sprintory").key("SPR")
                .template(ProjectTemplate.SCRUM).build();
        WorkspaceMember member = WorkspaceMember.builder().workspace(workspace).user(user).role(Role.WORKSPACE_ADMIN).build();
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.INTEGRATION_MANAGE))
                .thenReturn(new ProjectAccessResult(project, member, null, Set.of(ProjectPermission.INTEGRATION_MANAGE)));
        when(connections.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void authorizeListsTheUsersRepositoriesSortedAndConnectStoresTheChosenOneWithAnAuditEntry() {
        when(github.exchangeCode("code-1")).thenReturn("user-token");
        when(github.repositoriesOf("user-token")).thenReturn(List.of(
                new GitHubClient.Repository(11L, 200L, "zeta/web", true),
                new GitHubClient.Repository(11L, 100L, "Alpha/api", false)));
        when(connections.findAllByProject(PROJECT_ID)).thenReturn(List.of(
                new GitHubRepositoryConnection(project, 200L, 11L, "zeta/web", user, Instant.now())));

        GitHubAuthorizeResponse authorized = service.authorize(user, PROJECT_ID, "code-1");

        assertEquals(List.of("Alpha/api", "zeta/web"),
                authorized.repositories().stream().map(GitHubAuthorizeResponse.Repository::fullName).toList());
        assertFalse(authorized.repositories().get(0).alreadyConnected());
        assertTrue(authorized.repositories().get(1).alreadyConnected());

        service.connect(user, PROJECT_ID, new ConnectRepositoryRequest(authorized.connectToken(), 100L));

        ArgumentCaptor<GitHubRepositoryConnection> saved = ArgumentCaptor.forClass(GitHubRepositoryConnection.class);
        verify(connections).save(saved.capture());
        assertEquals(100L, saved.getValue().getGithubRepositoryId());
        assertEquals(11L, saved.getValue().getInstallationId());
        assertEquals("Alpha/api", saved.getValue().getFullName());
        verify(auditLog).record(eq(workspace), eq(user), eq(AuditAction.GITHUB_REPOSITORY_CONNECTED),
                any(AuditTarget.class), eq(project), eq(AuditChange.of("repository", null, "Alpha/api")));
    }

    @Test
    void aReadOnlyProjectIsRefusedBeforeGitHubIsCalled() {
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.INTEGRATION_MANAGE))
                .thenThrow(ProjectLifecycleConflictException.readOnly());

        assertThrows(ProjectLifecycleConflictException.class, () -> service.authorize(user, PROJECT_ID, "code-1"));

        verifyNoInteractions(github);
    }

    @Test
    void aConnectTokenOfAnotherUserOrProjectOrWithoutTheRepositoryIsRefused() {
        String othersToken = jwt.generateGitHubConnectToken("someone@example.com", PROJECT_ID, List.of("11:100:a/b"));
        String otherProjectsToken = jwt.generateGitHubConnectToken("ada@example.com", 4L, List.of("11:100:a/b"));
        String token = jwt.generateGitHubConnectToken("ada@example.com", PROJECT_ID, List.of("11:100:a/b"));

        assertEquals(ErrorCode.INVALID_TOKEN, refusal(othersToken, 100L).getCode());
        assertEquals(ErrorCode.INVALID_TOKEN, refusal(otherProjectsToken, 100L).getCode());
        assertEquals(ErrorCode.BAD_REQUEST, refusal(token, 999L).getCode());
        verify(connections, never()).save(any());
    }

    @Test
    void aSixthRepositoryAndARepositoryConnectedTwiceAreRefused() {
        String token = jwt.generateGitHubConnectToken("ada@example.com", PROJECT_ID, List.of("11:100:ahmed/web"));
        when(connections.countByProjectIdAndDisconnectedAtIsNull(PROJECT_ID)).thenReturn(5L);
        assertEquals(ErrorCode.GITHUB_REPOSITORY_LIMIT_REACHED, refusal(token, 100L).getCode());

        when(connections.countByProjectIdAndDisconnectedAtIsNull(PROJECT_ID)).thenReturn(1L);
        when(connections.existsByProjectIdAndGithubRepositoryIdAndDisconnectedAtIsNull(PROJECT_ID, 100L)).thenReturn(true);
        GitHubIntegrationException duplicate = refusal(token, 100L);
        assertEquals(ErrorCode.GITHUB_REPOSITORY_ALREADY_CONNECTED, duplicate.getCode());
        assertEquals("ahmed/web is already connected to this project.", duplicate.getMessage());
        verifyNoInteractions(auditLog);
    }

    @Test
    void eachSwitchWritesAnAuditEntryOnlyWhenItsValueChanges() {
        assertThrows(BadRequestException.class,
                () -> service.setAutoMove(user, PROJECT_ID, new AutoMoveRequest(null, null)));
        service.setAutoMove(user, PROJECT_ID, new AutoMoveRequest(true, false));
        verifyNoInteractions(auditLog);

        service.setAutoMove(user, PROJECT_ID, new AutoMoveRequest(false, null));
        assertFalse(project.isGithubAutoMove());
        assertFalse(project.isGithubBranchCommits());
        verify(auditLog).record(eq(workspace), eq(user), eq(AuditAction.GITHUB_AUTO_MOVE_CHANGED),
                any(AuditTarget.class), eq(project), eq(AuditChange.of("autoMove", "true", "false")));

        service.setAutoMove(user, PROJECT_ID, new AutoMoveRequest(null, true));
        assertFalse(project.isGithubAutoMove());
        assertTrue(project.isGithubBranchCommits());
        verify(auditLog).record(eq(workspace), eq(user), eq(AuditAction.GITHUB_BRANCH_COMMITS_CHANGED),
                any(AuditTarget.class), eq(project), eq(AuditChange.of("branchCommits", "false", "true")));
    }

    @Test
    void aConnectTokenNeverAuthenticatesHttp() {
        assertFalse(jwt.isValid(jwt.generateGitHubConnectToken("ada@example.com", PROJECT_ID, List.of())));
        assertTrue(jwt.isValid(jwt.generateAccessToken("ada@example.com")));
    }

    private GitHubIntegrationException refusal(String token, Long repositoryId) {
        return assertThrows(GitHubIntegrationException.class,
                () -> service.connect(user, PROJECT_ID, new ConnectRepositoryRequest(token, repositoryId)));
    }
}
