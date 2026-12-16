package team.sprintory_backend.github.dto;

/**
 * §3.5: the GitHub switches of a project. Either may be left out (null = unchanged), but not both.
 * Wrapper types, so a missing value is not "Malformed request body".
 */
public record AutoMoveRequest(Boolean autoMove, Boolean branchCommits) {
}
