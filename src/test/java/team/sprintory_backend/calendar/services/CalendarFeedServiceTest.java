package team.sprintory_backend.calendar.services;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import team.sprintory_backend.calendar.dto.CalendarFeedCreatedResponse;
import team.sprintory_backend.calendar.exceptions.CalendarFeedException;
import team.sprintory_backend.calendar.models.CalendarFeed;
import team.sprintory_backend.calendar.repositories.CalendarFeedRepository;
import team.sprintory_backend.exceptionHandler.ErrorCode;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.milestone.models.Milestone;
import team.sprintory_backend.milestone.repositories.MilestoneRepository;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectBoard;
import team.sprintory_backend.project.models.ProjectBoardColumn;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.models.ProjectTemplate;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.security.auth.services.OpaqueTokens;
import team.sprintory_backend.sprint.models.Sprint;
import team.sprintory_backend.sprint.repositories.SprintRepository;
import team.sprintory_backend.task.models.Task;
import team.sprintory_backend.task.repositories.TaskRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.models.Workspace;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Calendar feeds (docs/integrations-docs.md §5–6). */
class CalendarFeedServiceTest {

    private static final Long PROJECT_ID = 3L;
    private static final String TOKEN = "project-feed-token";

    private CalendarFeedRepository feeds;
    private ProjectAccess access;
    private TaskRepository tasks;
    private SprintRepository sprints;
    private MilestoneRepository milestones;
    private CalendarFeedService service;
    private User user;
    private Project project;

    @BeforeEach
    void setUp() {
        feeds = mock(CalendarFeedRepository.class);
        access = mock(ProjectAccess.class);
        tasks = mock(TaskRepository.class);
        sprints = mock(SprintRepository.class);
        milestones = mock(MilestoneRepository.class);
        service = new CalendarFeedService(feeds, access, tasks, sprints, milestones);
        ReflectionTestUtils.setField(service, "frontendUrl", "http://front");
        ReflectionTestUtils.setField(service, "taskPath", "/w/{workspaceId}/p/{projectId}/tasks/{taskId}");
        ReflectionTestUtils.setField(service, "sprintPath", "/w/{workspaceId}/p/{projectId}/sprints/{sprintId}");
        ReflectionTestUtils.setField(service, "milestonePath", "/w/{workspaceId}/p/{projectId}/milestones");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        user = User.builder().id(42L).firstName("Ada").lastName("Lovelace").email("ada@example.com").build();
        Workspace workspace = Workspace.builder().id(9L).name("Acme").slug("acme").build();
        project = Project.builder().id(PROJECT_ID).workspace(workspace).name("Mobile app").key("MOB")
                .template(ProjectTemplate.SCRUM).build();
        when(feeds.findByTokenHash(anyString())).thenReturn(Optional.empty());
        when(feeds.findByTokenHash(OpaqueTokens.hash(TOKEN)))
                .thenReturn(Optional.of(new CalendarFeed(user, project, OpaqueTokens.hash(TOKEN))));
        canStill(Set.of(ProjectPermission.VIEW_WORK, ProjectPermission.CALENDAR_FEED));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void creatingStoresOnlyTheHashOfTheTokenInTheUrl() {
        CalendarFeedCreatedResponse created = service.createPersonal(user);

        String token = created.url().replaceFirst("^http://localhost/api/v1/ical/", "").replaceFirst("\\.ics$", "");
        ArgumentCaptor<CalendarFeed> saved = ArgumentCaptor.forClass(CalendarFeed.class);
        verify(feeds).save(saved.capture());
        assertEquals(OpaqueTokens.hash(token), saved.getValue().getTokenHash());
        assertFalse(token.isBlank());
    }

    @Test
    void regeneratingReplacesTheTokenSoTheOldUrlStopsWorking() {
        CalendarFeed existing = new CalendarFeed(user, null, OpaqueTokens.hash("old-token"));
        when(feeds.findByUserIdAndProjectIsNull(42L)).thenReturn(Optional.of(existing));

        service.createPersonal(user);

        assertFalse(OpaqueTokens.hash("old-token").equals(existing.getTokenHash()));
        assertThrows(ResourceNotFoundException.class, () -> service.download("old-token"));
    }

    @Test
    void theProjectFeedHoldsSprintsMilestonesAndDueTasks() {
        Sprint sprint = new Sprint(project, 3, "Sprint 3", "", null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14));
        sprint.setId(7L);
        when(sprints.findByProjectIdAndStatusInOrderByNumberAsc(any(), any())).thenReturn(List.of(sprint));
        Milestone beta = new Milestone(project, "Beta release", LocalDate.of(2026, 12, 20), null, user);
        ReflectionTestUtils.setField(beta, "id", 4L);
        when(milestones.findListByProjectId(PROJECT_ID)).thenReturn(List.of(beta));
        ProjectBoardColumn toDo = new ProjectBoardColumn(new ProjectBoard(project), "To Do", 0);
        Task task = Task.builder().id(42L).project(project).number(12).key("MOB-12").title("Login page")
                .status(toDo).dueDate(LocalDate.of(2026, 12, 10)).build();
        when(tasks.findByProjectIdAndDueDateIsNotNull(PROJECT_ID)).thenReturn(List.of(task));

        String ics = service.download(TOKEN);

        assertTrue(ics.contains("X-WR-CALNAME:Sprintory: Mobile app"), ics);
        assertTrue(ics.contains("UID:sprint-7@sprintory"), ics);
        assertTrue(ics.contains("SUMMARY:Milestone: Beta release"), ics);
        assertTrue(ics.contains("SUMMARY:[MOB-12] Login page"), ics);
        assertTrue(ics.contains("URL:http://front/w/9/p/3/tasks/42"), ics);
    }

    @Test
    void aProjectFeedAnswers404OnceItsOwnerLostAccessOrIsOnlyAViewer() {
        canStill(Set.of(ProjectPermission.VIEW_WORK));
        assertThrows(ResourceNotFoundException.class, () -> service.download(TOKEN));

        when(access.requireVisible(PROJECT_ID, user)).thenThrow(new ResourceNotFoundException("Project not found."));
        assertThrows(ResourceNotFoundException.class, () -> service.download(TOKEN));
    }

    @Test
    void aCompletedProjectGivesACalendarWithoutEvents() {
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);

        String ics = service.download(TOKEN);

        assertTrue(ics.contains("BEGIN:VCALENDAR"), ics);
        assertFalse(ics.contains("BEGIN:VEVENT"), ics);
        verifyNoInteractions(tasks, sprints, milestones);
    }

    @Test
    void noProjectFeedCanBeCreatedForACompletedProject() {
        project.setLifecycleStatus(ProjectLifecycleState.COMPLETED);
        when(access.requireActive(PROJECT_ID, user, ProjectPermission.CALENDAR_FEED))
                .thenReturn(new ProjectAccessResult(project, null, null, Set.of(ProjectPermission.CALENDAR_FEED)));

        CalendarFeedException refused = assertThrows(CalendarFeedException.class,
                () -> service.createForProject(user, PROJECT_ID));

        assertEquals(ErrorCode.CONFLICT, refused.getCode());
        verify(feeds, never()).save(any());
    }

    @Test
    void the31stDownloadOfATokenWithinAMinuteIsRefused() {
        for (int i = 0; i < CalendarFeedService.DOWNLOADS_PER_MINUTE; i++) {
            assertThrows(ResourceNotFoundException.class, () -> service.download("unknown-token"));
        }
        CalendarFeedException refused = assertThrows(CalendarFeedException.class, () -> service.download("unknown-token"));
        assertEquals(429, refused.getStatus());
    }

    private void canStill(Set<ProjectPermission> permissions) {
        when(access.requireVisible(PROJECT_ID, user)).thenReturn(new ProjectAccessResult(project, null, null, permissions));
    }
}
