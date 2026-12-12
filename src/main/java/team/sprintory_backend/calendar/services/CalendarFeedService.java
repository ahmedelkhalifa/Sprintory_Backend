package team.sprintory_backend.calendar.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import team.sprintory_backend.calendar.dto.CalendarFeedCreatedResponse;
import team.sprintory_backend.calendar.dto.CalendarFeedsResponse;
import team.sprintory_backend.calendar.exceptions.CalendarFeedException;
import team.sprintory_backend.calendar.models.CalendarFeed;
import team.sprintory_backend.calendar.repositories.CalendarFeedRepository;
import team.sprintory_backend.common.SlidingWindowRateLimiter;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.security.auth.services.OpaqueTokens;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.models.SprintStatus;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Private iCal feeds (R28, docs/integrations-docs.md §5–6). Only the token's hash is stored, so
 * the URL is returned once. Every download is built from the database with the owner's current
 * access; nothing is cached. Never log a token or a feed URL.
 */
@Service
@RequiredArgsConstructor
public class CalendarFeedService {

    static final int DOWNLOADS_PER_MINUTE = 30;
    private static final String FEED_NOT_FOUND = "Calendar feed not found.";

    private final CalendarFeedRepository feeds;
    private final ProjectAccess access;
    private final TaskRepository tasks;
    private final SprintRepository sprints;
    private final MilestoneRepository milestones;
    /** Per token hash; checked before the lookup, so unknown tokens are limited too. */
    private final SlidingWindowRateLimiter downloads =
            new SlidingWindowRateLimiter(DOWNLOADS_PER_MINUTE, Duration.ofMinutes(1));

    // Not final: @Value on a final field with @RequiredArgsConstructor fails at startup.
    @Value("${app.frontend-url}")
    private String frontendUrl;
    @Value("${app.notifications.task-path}")
    private String taskPath;
    @Value("${app.integrations.calendar.sprint-path}")
    private String sprintPath;
    @Value("${app.integrations.calendar.milestone-path}")
    private String milestonePath;

    /** §5.1. */
    @Transactional(readOnly = true)
    public CalendarFeedsResponse list(User user) {
        CalendarFeedsResponse.Personal personal = null;
        List<CalendarFeedsResponse.ProjectFeed> projectFeeds = new ArrayList<>();
        for (CalendarFeed feed : feeds.findAllByUser(user.getId())) {
            Project project = feed.getProject();
            if (project == null) {
                personal = new CalendarFeedsResponse.Personal(linkCreatedAt(feed));
            } else if (visible(project.getId(), user).isPresent()) {
                projectFeeds.add(new CalendarFeedsResponse.ProjectFeed(project.getId(), project.getName(),
                        project.getKey(), linkCreatedAt(feed)));
            }
        }
        projectFeeds.sort(Comparator.comparing(CalendarFeedsResponse.ProjectFeed::projectName,
                String.CASE_INSENSITIVE_ORDER));
        return new CalendarFeedsResponse(personal, projectFeeds);
    }

    /** §5.2: creates the personal feed, or regenerates it (the old URL answers 404 at once). */
    @Transactional
    public CalendarFeedCreatedResponse createPersonal(User user) {
        return issue(feeds.findByUserIdAndProjectIsNull(user.getId()).orElse(null), user, null);
    }

    /** §5.2. */
    @Transactional
    public void deletePersonal(User user) {
        feeds.delete(feeds.findByUserIdAndProjectIsNull(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException(FEED_NOT_FOUND)));
    }

    /** §5.3: {@code CALENDAR_FEED}, an active workspace and an ACTIVE project. */
    @Transactional
    public CalendarFeedCreatedResponse createForProject(User user, Long projectId) {
        Project project = access.requireActive(projectId, user, ProjectPermission.CALENDAR_FEED).project();
        if (project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            throw CalendarFeedException.readOnlyProject();
        }
        return issue(feeds.findByUserIdAndProjectId(user.getId(), projectId).orElse(null), user, project);
    }

    /** §5.4: one's own feed, in any role and in read-only states. */
    @Transactional
    public void deleteForProject(User user, Long projectId) {
        access.requireVisible(projectId, user);
        feeds.delete(feeds.findByUserIdAndProjectId(user.getId(), projectId)
                .orElseThrow(() -> new ResourceNotFoundException(FEED_NOT_FOUND)));
    }

    /** §5.5: the iCalendar document of a token. */
    @Transactional(readOnly = true)
    public String download(String token) {
        String hash = OpaqueTokens.hash(token);
        if (!downloads.tryAcquire(hash)) {
            throw CalendarFeedException.rateLimited();
        }
        CalendarFeed feed = feeds.findByTokenHash(hash).orElseThrow(() -> new ResourceNotFoundException(FEED_NOT_FOUND));
        Instant now = Instant.now();
        if (feed.getProject() == null) {
            return CalendarRenderer.render("Sprintory: My tasks",
                    tasks.findPersonalCalendarTasks(feed.getUser().getId()).stream().map(this::taskEvent).toList(), now);
        }
        Project project = feed.getProject();
        // The owner's access today: removed from the project, or now only a Viewer, gives 404 (criterion 15).
        if (visible(project.getId(), feed.getUser())
                .filter(checked -> checked.can(ProjectPermission.CALENDAR_FEED)).isEmpty()) {
            throw new ResourceNotFoundException(FEED_NOT_FOUND);
        }
        String name = "Sprintory: " + project.getName();
        if (project.getWorkspace().isArchived() || project.getLifecycleStatus() != ProjectLifecycleState.ACTIVE) {
            return CalendarRenderer.render(name, List.of(), now); // criterion 17
        }
        List<CalendarRenderer.Event> events = new ArrayList<>();
        for (Sprint sprint : sprints.findByProjectIdAndStatusInOrderByNumberAsc(project.getId(),
                List.of(SprintStatus.PLANNED, SprintStatus.ACTIVE, SprintStatus.COMPLETED))) {
            if (sprint.getStartDate() != null && sprint.getEndDate() != null) {
                events.add(new CalendarRenderer.Event("sprint-" + sprint.getId() + "@sprintory", sprint.getName(),
                        sprint.getStartDate(), sprint.getEndDate(), project.getName(),
                        frontendUrl + fill(sprintPath, project).replace("{sprintId}", String.valueOf(sprint.getId()))));
            }
        }
        for (Milestone milestone : milestones.findListByProjectId(project.getId())) {
            events.add(new CalendarRenderer.Event("milestone-" + milestone.getId() + "@sprintory",
                    "Milestone: " + milestone.getName(), milestone.getTargetDate(), milestone.getTargetDate(),
                    project.getName(), frontendUrl + fill(milestonePath, project)));
        }
        tasks.findByProjectIdAndDueDateIsNotNull(project.getId()).forEach(task -> events.add(taskEvent(task)));
        return CalendarRenderer.render(name, events, now);
    }

    private CalendarRenderer.Event taskEvent(Task task) {
        Project project = task.getProject();
        return new CalendarRenderer.Event("task-" + task.getId() + "@sprintory",
                "[" + task.getKey() + "] " + task.getTitle(), task.getDueDate(), task.getDueDate(),
                project.getName() + " · " + task.getStatus().getName(),
                frontendUrl + fill(taskPath, project).replace("{taskId}", String.valueOf(task.getId()))
                        .replace("{taskKey}", task.getKey()));
    }

    /** Creates the feed or replaces its token; the raw token exists only in the returned URL. */
    private CalendarFeedCreatedResponse issue(CalendarFeed existing, User user, Project project) {
        String token = OpaqueTokens.generate();
        if (existing == null) {
            feeds.save(new CalendarFeed(user, project, OpaqueTokens.hash(token)));
        } else {
            existing.replaceToken(OpaqueTokens.hash(token));
        }
        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/ical/{token}.ics").buildAndExpand(token).toUriString();
        return new CalendarFeedCreatedResponse(url, Instant.now());
    }

    /** The person's access to the project, or empty when they can no longer see it. */
    private Optional<ProjectAccessResult> visible(Long projectId, User user) {
        try {
            return Optional.of(access.requireVisible(projectId, user));
        } catch (ResourceNotFoundException e) {
            return Optional.empty();
        }
    }

    /** The last token change: regenerating counts as a new link. */
    private static Instant linkCreatedAt(CalendarFeed feed) {
        LocalDateTime time = feed.getUpdatedAt() != null ? feed.getUpdatedAt() : feed.getCreatedAt();
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
    }

    private static String fill(String path, Project project) {
        return path.replace("{workspaceId}", String.valueOf(project.getWorkspace().getId()))
                .replace("{projectId}", String.valueOf(project.getId()));
    }
}
