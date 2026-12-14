package team.sprintory_backend.github.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** §3.2: the repositories this GitHub user can connect, and the token to send back in §3.3. */
public record GitHubAuthorizeResponse(String connectToken, List<Repository> repositories) {

    public record Repository(
            Long repositoryId,
            String fullName,
            @JsonProperty("private") boolean privateRepository,
            /** Already connected to THIS project (grey it out). */
            boolean alreadyConnected
    ) {
    }
}
