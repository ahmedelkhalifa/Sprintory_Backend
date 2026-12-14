package team.sprintory_backend.github.models;

/** A linked pull request's state, as the board badge shows it (R28, docs/integrations-docs.md §3.7). */
public enum PullRequestState {
    OPEN,
    CLOSED,
    MERGED
}
