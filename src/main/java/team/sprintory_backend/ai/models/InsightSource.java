package team.sprintory_backend.ai.models;

import java.net.URI;
import java.util.Objects;

/** Shared by rule explanations and future chat answers. */
public record InsightSource(SourceType type, long id, String label, String link) {
    public InsightSource {
        Objects.requireNonNull(type);
        if (id <= 0 || label == null || label.isBlank() || link == null
                || !link.startsWith("/workspaces/") || link.contains("\\") || link.contains("%")) {
            throw new IllegalArgumentException("Invalid source");
        }
        URI uri = URI.create(link);
        if (uri.isAbsolute() || uri.getRawAuthority() != null || !uri.normalize().equals(uri)) {
            throw new IllegalArgumentException("Invalid source path");
        }
    }
}
