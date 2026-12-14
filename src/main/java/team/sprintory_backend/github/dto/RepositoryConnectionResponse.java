package team.sprintory_backend.github.dto;

import team.sprintory_backend.common.dto.UserRef;
import team.sprintory_backend.github.models.GitHubRepositoryConnection;

import java.time.Instant;

/** One connected (or formerly connected) repository (docs/integrations-docs.md §2). */
public record RepositoryConnectionResponse(
        Long id,
        Long repositoryId,
        /** As it was when connected. */
        String fullName,
        String url,
        /** Null if that account was deleted. */
        UserRef connectedBy,
        Instant connectedAt,
        /** Set = "Repository disconnected". */
        Instant disconnectedAt
) {
    public static RepositoryConnectionResponse of(GitHubRepositoryConnection connection) {
        return new RepositoryConnectionResponse(connection.getId(), connection.getGithubRepositoryId(),
                connection.getFullName(), "https://github.com/" + connection.getFullName(),
                UserRef.of(connection.getConnectedBy()), connection.getConnectedAt(), connection.getDisconnectedAt());
    }
}
