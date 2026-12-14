package team.sprintory_backend.calendar.dto;

import java.time.Instant;
import java.util.List;

/** §5.1: the caller's own feeds, never their URLs. */
public record CalendarFeedsResponse(
        /** Null = no personal feed. */
        Personal personal,
        /** Projects the caller can still see, by name ignoring case. */
        List<ProjectFeed> projects
) {
    /** {@code createdAt}: when the current link was created (regenerating resets it). */
    public record Personal(Instant createdAt) {
    }

    public record ProjectFeed(Long projectId, String projectName, String projectKey, Instant createdAt) {
    }
}
