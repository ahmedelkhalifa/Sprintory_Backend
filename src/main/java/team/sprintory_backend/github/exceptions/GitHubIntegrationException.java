package team.sprintory_backend.github.exceptions;

import team.sprintory_backend.exceptionHandler.ErrorCode;

/**
 * Every 400, 409 and 502 of the GitHub integration (docs/integrations-docs.md §3, "Error
 * messages"). It carries its own status and code, so one handler maps them all. Build it through
 * the factories, which hold the documented messages.
 */
public class GitHubIntegrationException extends RuntimeException {

    private final int status;
    private final ErrorCode code;

    private GitHubIntegrationException(int status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public ErrorCode getCode() {
        return code;
    }

    public static GitHubIntegrationException authorizationFailed() {
        return new GitHubIntegrationException(400, ErrorCode.GITHUB_AUTHORIZATION_FAILED,
                "GitHub did not accept the authorization. Connect again.");
    }

    public static GitHubIntegrationException connectTokenExpired() {
        return new GitHubIntegrationException(400, ErrorCode.INVALID_TOKEN,
                "The GitHub authorization has expired. Connect again.");
    }

    public static GitHubIntegrationException repositoryNotAvailable() {
        return new GitHubIntegrationException(400, ErrorCode.BAD_REQUEST,
                "This repository is not available. Connect again.");
    }

    public static GitHubIntegrationException limitReached(int limit) {
        return new GitHubIntegrationException(409, ErrorCode.GITHUB_REPOSITORY_LIMIT_REACHED,
                "A project can have at most " + limit + " connected repositories.");
    }

    public static GitHubIntegrationException alreadyConnected(String fullName) {
        return new GitHubIntegrationException(409, ErrorCode.GITHUB_REPOSITORY_ALREADY_CONNECTED,
                fullName + " is already connected to this project.");
    }

    /** The project is completed or archived. */
    public static GitHubIntegrationException readOnlyProject() {
        return new GitHubIntegrationException(409, ErrorCode.CONFLICT,
                "Integrations are read-only when the project is completed or archived.");
    }

    public static GitHubIntegrationException unavailable() {
        return new GitHubIntegrationException(502, ErrorCode.GITHUB_UNAVAILABLE,
                "GitHub could not be reached. Try again later.");
    }
}
