package team.sprintory_backend.github.dto;

import team.sprintory_backend.github.models.GitHubLink;
import team.sprintory_backend.github.models.GitHubLinkType;
import team.sprintory_backend.github.models.PullRequestState;

import java.time.Instant;

/** One entry of a task's GitHub section (docs/integrations-docs.md §3.6). */
public record GitHubLinkResponse(
        Long id,
        GitHubLinkType type,
        String title,
        /** PR number; null for branches and commits. */
        Integer number,
        /** PRs only. */
        PullRequestState state,
        String author,
        String url,
        String repository,
        boolean repositoryDisconnected,
        Instant occurredAt
) {
    /** The link's connection must be loaded (the page query fetches it). */
    public static GitHubLinkResponse of(GitHubLink link) {
        return new GitHubLinkResponse(link.getId(), link.getType(), link.getTitle(), link.getPrNumber(),
                link.getState(), link.getAuthor(), link.getUrl(), link.getConnection().getFullName(),
                link.getConnection().isDisconnected(), link.getOccurredAt());
    }
}
