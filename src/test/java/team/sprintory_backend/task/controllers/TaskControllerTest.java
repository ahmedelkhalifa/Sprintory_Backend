package team.sprintory_backend.task.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.HttpStatus;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.task.api.TaskHistoryOrder;
import team.sprintory_backend.task.api.TaskListOrder;
import team.sprintory_backend.task.api.TaskSearchFilters;
import team.sprintory_backend.task.dto.CreateTaskRequest;
import team.sprintory_backend.task.dto.MoveTaskRequest;
import team.sprintory_backend.task.dto.ReorderBacklogRequest;
import team.sprintory_backend.task.dto.TaskHistoryEntryResponse;
import team.sprintory_backend.task.dto.TaskResponse;
import team.sprintory_backend.task.dto.UpdateTaskRequest;
import team.sprintory_backend.task.models.TaskPriority;
import team.sprintory_backend.task.models.TaskType;
import team.sprintory_backend.task.services.TaskApiService;
import team.sprintory_backend.user.models.User;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Controller tests without fabricated task entities or database. */
class TaskControllerTest {
    private TaskApiService service;
    private TaskController controller;
    private User user;
    private AppUserDetails principal;
    private TaskResponse task;

    @BeforeEach
    void setUp() {
        service = mock(TaskApiService.class);
        controller = new TaskController(service);
        user = User.builder().id(17L).firstName("Ada").lastName("Lovelace")
                .email("ada@example.com").build();
        principal = new AppUserDetails(user);
        task = new TaskResponse(42L, 3L, "PMP-42", "Fix bug", TaskType.BUG,
                TaskPriority.HIGH, 5L, "To Do", null, 0, List.of("backend"),
                null, null, null, null);
    }

    @Test
    void createReturns201AndDelegatesTypedRequest() {
        var request = new CreateTaskRequest("Fix bug", TaskType.BUG, TaskPriority.HIGH,
                null, 0, List.of("backend"), null);
        when(service.create(user, 3L, request)).thenReturn(task);
        var response = controller.create(principal, 3L, request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertSame(task, response.getBody());
    }

    @Test
    void listNormalizesAndCombinesAllFiltersAndDropsSort() {
        var inputPage = PageRequest.of(2, 15, org.springframework.data.domain.Sort.by("unknownColumn"));
        var expectedPage = PageRequest.of(2, 15);
        var filters = new TaskSearchFilters("PMP-", "BUG", "HIGH", 5L, 7L, "backend");
        var result = new PageResponse<>(List.of(task), 2, 15, 31, 3);
        when(service.list(user, 3L, filters, TaskListOrder.BOARD, expectedPage)).thenReturn(result);

        assertSame(result, controller.list(principal, 3L, " PMP- ", "bug", "high",
                5L, 7L, " backend ", null, null, null, null, null, null, null, null, "board", inputPage));
        verify(service).list(user, 3L, filters, TaskListOrder.BOARD, expectedPage);
    }

    @Test
    void listDelegatesMultiAssigneeFilterAndSubtaskMode() {
        var filters = new TaskSearchFilters(null, null, null, null, null, null,
                null, null, null, null, null, List.of(7L, 9L), true);
        var pageable = PageRequest.of(0, 20);
        var result = new PageResponse<>(List.of(task), 0, 20, 1, 1);
        when(service.list(user, 3L, filters, TaskListOrder.BOARD, pageable)).thenReturn(result);
        assertSame(result, controller.list(principal, 3L, null, null, null, null, null,
                null, null, null, null, null, null, List.of(9L, 7L, 9L), true, null, "board", pageable));
    }

    @Test
    void httpBindsCommaSeparatedAssigneeIds() throws Exception {
        var filters = new TaskSearchFilters(null, null, null, null, null, null,
                null, null, null, null, null, List.of(7L, 9L), true);
        var pageable = PageRequest.of(0, 20);
        when(service.list(user, 3L, filters, TaskListOrder.BOARD, pageable))
                .thenReturn(new PageResponse<>(List.of(task), 0, 20, 1, 1));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            var mvc = MockMvcBuilders.standaloneSetup(controller)
                    .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver(),
                            new PageableHandlerMethodArgumentResolver()).build();
            mvc.perform(get("/api/v1/projects/3/tasks")
                            .param("assigneeIds", "9,7,9")
                            .param("includeSubtaskAssignees", "true")
                            .param("order", "board")
                            .param("page", "0").param("size", "20"))
                    .andExpect(status().isOk());
            verify(service).list(user, 3L, filters, TaskListOrder.BOARD, pageable);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void readEditAndDeleteDelegateToService() {
        when(service.get(user, 3L, 42L)).thenReturn(task);
        assertSame(task, controller.get(principal, 3L, 42L));

        var request = new UpdateTaskRequest("New title", null, null, 8L,
                null, null, null, null, false, false, false);
        when(service.update(user, 3L, 42L, request)).thenReturn(task);
        assertSame(task, controller.update(principal, 3L, 42L, request));

        assertEquals(HttpStatus.NO_CONTENT, controller.delete(principal, 3L, 42L).getStatusCode());
        verify(service).delete(user, 3L, 42L);

        when(service.restore(user, 3L, 42L)).thenReturn(task);
        assertSame(task, controller.restore(principal, 3L, 42L));
    }

    @Test
    void historyParsesTheOrderAndDropsSort() {
        var result = new PageResponse<>(List.<TaskHistoryEntryResponse>of(), 1, 10, 0, 0);
        when(service.history(user, 3L, 42L, TaskHistoryOrder.NEWEST, PageRequest.of(1, 10))).thenReturn(result);
        when(service.history(user, 3L, 42L, TaskHistoryOrder.OLDEST, PageRequest.of(1, 10))).thenReturn(result);

        assertSame(result, controller.history(principal, 3L, 42L, null,
                PageRequest.of(1, 10, org.springframework.data.domain.Sort.by("occurredAt"))));
        assertSame(result, controller.history(principal, 3L, 42L, "oldest", PageRequest.of(1, 10)));
        assertThrows(BadRequestException.class,
                () -> controller.history(principal, 3L, 42L, "sideways", PageRequest.of(0, 20)));
        verify(service, never()).history(user, 3L, 42L, TaskHistoryOrder.NEWEST, PageRequest.of(0, 20));
    }

    @Test
    void boardAndBacklogMovesDelegateToService() {
        var move = new MoveTaskRequest(6L, 40L);
        when(service.moveOnBoard(user, 3L, 42L, move)).thenReturn(task);
        assertSame(task, controller.moveOnBoard(principal, 3L, 42L, move));

        var reorder = new ReorderBacklogRequest(null);
        when(service.moveInBacklog(user, 3L, 42L, reorder)).thenReturn(task);
        assertSame(task, controller.moveInBacklog(principal, 3L, 42L, reorder));
    }
}
