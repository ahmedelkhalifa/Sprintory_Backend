package team.sprintory_backend.github.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.AuditAction;
import team.sprintory_backend.audit.models.AuditChange;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.audit.services.AuditLogService;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.github.dto.AutoMoveRequest;
import team.sprintory_backend.github.dto.ConnectRepositoryRequest;
import team.sprintory_backend.github.dto.GitHubAuthorizeResponse;
import team.sprintory_backend.github.dto.GitHubLinkResponse;
import team.sprintory_backend.github.dto.GitHubSettingsResponse;
import team.sprintory_backend.github.dto.RepositoryConnectionResponse;
import team.sprintory_backend.github.exceptions.GitHubIntegrationException;
import team.sprintory_backend.github.models.GitHubRepositoryConnection;
import team.sprintory_backend.github.repositories.GitHubLinkRepository;
import team.sprintory_backend.github.repositories.GitHubRepositoryConnectionRepository;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Connecting GitHub repositories to a project and reading a task's links (R28,
 * docs/integrations-docs.md §3). Changes need {@code INTEGRATION_MANAGE}, an active workspace and
 * an {@code ACTIVE} project, and run under the project row lock.
 */
@Service
@RequiredArgsConstructor
public class GitHubIntegrationService {

    static final int LIMIT = 5;
    private static final String CONNECTION_NOT_FOUND = "Repository connection not found.";

    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final GitHubRepositoryConnectionRepository connections;
    private final GitHubLinkRepository links;
    private final TaskRepository tasks;
    private final GitHubClient github;
    private final JwtService jwt;
    private final AuditLogService auditLog;

    /** §3.1: any project member and workspace admins, also in read-only states. */
    @Transactional(readOnly = true)
    public GitHubSettingsResponse settings(User actor, Long projectId) {
        return settingsOf(access.requireVisible(projectId, actor));
    }

    /**
     * §3.2. No transaction on purpose: the two GitHub calls can take seconds, and nothing is
     * written. The GitHub user token lives only in this method.
     */
    public GitHubAuthorizeResponse authorize(User actor, Long projectId, String code) {
        checkWritable(actor, projectId);
        List<GitHubClient.Repository> available = github.repositoriesOf(github.exchangeCode(code));
        Set<Long> connected = connections.findAllByProject(projectId).stream()
                .filter(connection -> !connection.isDisconnected())
                .map(GitHubRepositoryConnection::getGithubRepositoryId).collect(Collectors.toSet());
        List<GitHubAuthorizeResponse.Repository> repositories = available.stream()
                .sorted(Comparator.comparing(GitHubClient.Repository::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(repository -> new GitHubAuthorizeResponse.Repository(repository.repositoryId(),
                        repository.fullName(), repository.privateRepository(),
                        connected.contains(repository.repositoryId())))
                .toList();
        // GitHub names cannot contain ':', so the three parts split back cleanly (see connect).
        String connectToken = jwt.generateGitHubConnectToken(actor.getEmail(), projectId, available.stream()
                .map(repository -> repository.installationId() + ":" + repository.repositoryId() + ":"
                        + repository.fullName()).toList());
        return new GitHubAuthorizeResponse(connectToken, repositories);
    }

    /** §3.3. */
    @Transactional
    public RepositoryConnectionResponse connect(User actor, Long projectId, ConnectRepositoryRequest request) {
        Project project = writable(actor, projectId).project();
        String[] chosen = jwt.readGitHubConnectToken(request.connectToken(), actor.getEmail(), projectId)
                .orElseThrow(GitHubIntegrationException::connectTokenExpired).stream()
                .map(entry -> entry.split(":", 3))
                .filter(parts -> parts.length == 3 && parts[1].equals(String.valueOf(request.repositoryId())))
                .findFirst()
                .orElseThrow(GitHubIntegrationException::repositoryNotAvailable);
        if (connections.countByProjectIdAndDisconnectedAtIsNull(projectId) >= LIMIT) {
            throw GitHubIntegrationException.limitReached(LIMIT);
        }
        if (connections.existsByProjectIdAndGithubRepositoryIdAndDisconnectedAtIsNull(projectId, request.repositoryId())) {
            throw GitHubIntegrationException.alreadyConnected(chosen[2]);
        }
        GitHubRepositoryConnection connection = connections.save(new GitHubRepositoryConnection(project,
                request.repositoryId(), Long.parseLong(chosen[0]), chosen[2], actor, Instant.now()));
        auditLog.record(project.getWorkspace(), actor, AuditAction.GITHUB_REPOSITORY_CONNECTED,
                AuditTarget.project(project), project, AuditChange.of("repository", null, chosen[2]));
        return RepositoryConnectionResponse.of(connection);
    }

    /** §3.4: soft; the links stay on their tasks. */
    @Transactional
    public void disconnect(User actor, Long projectId, Long connectionId) {
        Project project = writable(actor, projectId).project();
        GitHubRepositoryConnection connection = connections
                .findByIdAndProjectIdAndDisconnectedAtIsNull(connectionId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(CONNECTION_NOT_FOUND));
        connection.disconnect(Instant.now());
        auditLog.record(project.getWorkspace(), actor, AuditAction.GITHUB_REPOSITORY_DISCONNECTED,
                AuditTarget.project(project), project, AuditChange.of("repository", connection.getFullName(), null));
    }

    /** §3.5: the same value changes nothing and writes no audit entry. */
    @Transactional
    public GitHubSettingsResponse setAutoMove(User actor, Long projectId, AutoMoveRequest request) {
        ProjectAccessResult checked = writable(actor, projectId);
        Project project = checked.project();
        boolean autoMove = request.autoMove();
        if (project.isGithubAutoMove() != autoMove) {
            project.setGithubAutoMove(autoMove);
            auditLog.record(project.getWorkspace(), actor, AuditAction.GITHUB_AUTO_MOVE_CHANGED,
                    AuditTarget.project(project), project,
                    AuditChange.of("autoMove", String.valueOf(!autoMove), String.valueOf(autoMove)));
        }
        return settingsOf(checked);
    }

    /** §3.6: {@code VIEW_WORK}; a deleted task gives 404 (its links come back with it). */
    @Transactional(readOnly = true)
    public PageResponse<GitHubLinkResponse> links(User actor, Long projectId, Long taskId, Pageable pageable) {
        access.require(projectId, actor, ProjectPermission.VIEW_WORK);
        tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        return PageResponse.from(links.findPageByTask(taskId, Pageables.withoutSort(pageable))
                .map(GitHubLinkResponse::of));
    }

    private GitHubSettingsResponse settingsOf(ProjectAccessResult checked) {
        Project project = checked.project();
        boolean canManage = checked.can(ProjectPermission.INTEGRATION_MANAGE)
                && !checked.workspaceMember().getWorkspace().isArchived()
                && project.getLifecycleStatus() == ProjectLifecycleState.ACTIVE;
        List<GitHubRepositoryConnection> all = connections.findAllByProject(project.getId());
        List<RepositoryConnectionResponse> list = Stream.concat(
                        all.stream().filter(connection -> !connection.isDisconnected())
                                .sorted(Comparator.comparing(GitHubRepositoryConnection::getConnectedAt)),
                        all.stream().filter(GitHubRepositoryConnection::isDisconnected)
                                .sorted(Comparator.comparing(GitHubRepositoryConnection::getDisconnectedAt).reversed()))
                .map(RepositoryConnectionResponse::of).toList();
        return new GitHubSettingsResponse(github.isConfigured(), github.installUrl(), github.authorizeUrl(),
                project.isGithubAutoMove(), canManage, list);
    }

    /** {@code INTEGRATION_MANAGE} (403), an active workspace (409) and an ACTIVE project (409). */
    private ProjectAccessResult checkWritable(User actor, Long projectId) {
        ProjectAccessResult checked = access.requireActive(projectId, actor, ProjectPermission.INTEGRATION_MANAGE);
        if (checked.project().getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            throw GitHubIntegrationException.readOnlyProject();
        }
        return checked;
    }

    /**
     * As {@link #checkWritable}, then the project row lock, and the lifecycle read again from the
     * database: the project may have been completed while this request waited for the lock.
     */
    private ProjectAccessResult writable(User actor, Long projectId) {
        ProjectAccessResult checked = checkWritable(actor, projectId);
        projects.lockById(projectId);
        if (projects.findLifecycleState(projectId).orElse(null) != ProjectLifecycleState.ACTIVE) {
            throw GitHubIntegrationException.readOnlyProject();
        }
        return checked;
    }
}
