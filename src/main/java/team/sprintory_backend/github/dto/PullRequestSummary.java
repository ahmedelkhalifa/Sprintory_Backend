package team.sprintory_backend.github.dto;

import team.sprintory_backend.github.models.GitHubLink;
import team.sprintory_backend.github.models.PullRequestState;

/** {@code TaskResponse.pullRequest}: the board badge (docs/integrations-docs.md §3.7). */
public record PullRequestSummary(Integer number, PullRequestState state, String url) {

    /** Null when the task has no pull request link. */
    public static PullRequestSummary of(GitHubLink link) {
        return link == null ? null : new PullRequestSummary(link.getPrNumber(), link.getState(), link.getUrl());
    }
}
