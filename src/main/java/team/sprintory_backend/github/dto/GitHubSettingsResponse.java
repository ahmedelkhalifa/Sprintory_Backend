package team.sprintory_backend.github.dto;

import java.util.List;

/** The Integrations settings (R28, docs/integrations-docs.md §2 and §3.1). */
public record GitHubSettingsResponse(
        /** False when the server has no GitHub App settings; the URLs are then null. */
        boolean configured,
        String installUrl,
        String authorizeUrl,
        boolean autoMove,
        /** Pushed commits are also linked to the tasks named in their branch (§4.3). */
        boolean branchCommits,
        /** The caller holds INTEGRATION_MANAGE and the project is writable now. */
        boolean canManage,
        /** Active ones first by connectedAt, then disconnected ones newest first. */
        List<RepositoryConnectionResponse> connections
) {
}
