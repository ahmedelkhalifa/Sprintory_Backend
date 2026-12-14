package team.sprintory_backend.calendar.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.calendar.dto.CalendarFeedCreatedResponse;
import team.sprintory_backend.calendar.dto.CalendarFeedsResponse;
import team.sprintory_backend.calendar.services.CalendarFeedService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.nio.charset.StandardCharsets;

/** Calendar feeds (R28), contract docs/integrations-docs.md §5. Rules live in {@link CalendarFeedService}. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CalendarFeedController {

    private static final MediaType CALENDAR = new MediaType("text", "calendar", StandardCharsets.UTF_8);

    private final CalendarFeedService calendarFeeds;

    /** §5.1. */
    @GetMapping("/calendar-feeds")
    public CalendarFeedsResponse list(@AuthenticationPrincipal AppUserDetails principal) {
        return calendarFeeds.list(principal.getUser());
    }

    /** §5.2: create or regenerate. */
    @PostMapping("/calendar-feeds/personal")
    public ResponseEntity<CalendarFeedCreatedResponse> createPersonal(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(calendarFeeds.createPersonal(principal.getUser()));
    }

    /** §5.2. */
    @DeleteMapping("/calendar-feeds/personal")
    public ResponseEntity<Void> deletePersonal(@AuthenticationPrincipal AppUserDetails principal) {
        calendarFeeds.deletePersonal(principal.getUser());
        return ResponseEntity.noContent().build();
    }

    /** §5.3: create or regenerate. */
    @PostMapping("/projects/{projectId}/calendar-feed")
    public ResponseEntity<CalendarFeedCreatedResponse> createForProject(@AuthenticationPrincipal AppUserDetails principal,
                                                                        @PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarFeeds.createForProject(principal.getUser(), projectId));
    }

    /** §5.4. */
    @DeleteMapping("/projects/{projectId}/calendar-feed")
    public ResponseEntity<Void> deleteForProject(@AuthenticationPrincipal AppUserDetails principal,
                                                 @PathVariable Long projectId) {
        calendarFeeds.deleteForProject(principal.getUser(), projectId);
        return ResponseEntity.noContent().build();
    }

    /**
     * §5.5, called by calendar apps without a login: the token is the credential. The content type
     * is set here, not with {@code produces}, so error responses can still be written as JSON.
     * {@code no-store} keeps proxies from caching private dates.
     */
    @GetMapping("/ical/{token}.ics")
    public ResponseEntity<String> download(@PathVariable String token) {
        return ResponseEntity.ok().contentType(CALENDAR).cacheControl(CacheControl.noStore())
                .body(calendarFeeds.download(token));
    }
}
