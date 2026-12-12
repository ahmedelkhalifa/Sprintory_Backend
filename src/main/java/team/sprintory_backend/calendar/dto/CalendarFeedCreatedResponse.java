package team.sprintory_backend.calendar.dto;

import java.time.Instant;

/** §5.2, §5.3: the feed URL, shown ONCE; the server keeps only a hash of its token. */
public record CalendarFeedCreatedResponse(String url, Instant createdAt) {
}
