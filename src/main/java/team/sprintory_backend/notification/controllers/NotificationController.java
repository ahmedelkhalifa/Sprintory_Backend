package team.sprintory_backend.notification.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import team.sprintory_backend.common.Pageables;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.notification.dto.NotificationResponse;
import team.sprintory_backend.notification.dto.NotificationTargetResponse;
import team.sprintory_backend.notification.dto.UnreadCountResponse;
import team.sprintory_backend.notification.services.NotificationService;
import team.sprintory_backend.notification.services.NotificationStreamService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

/**
 * R27: the caller's own notifications, across all workspaces, and their live stream. There is
 * no endpoint to create, edit or delete one. Contract: docs/notifications-docs.md §3.1–3.5.
 */
@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationStreamService streamService;

    /**
     * The live bell: a Server-Sent Events stream of {@code notification} and {@code unread-count}
     * events (contract §4). The two headers keep proxies (Nginx Proxy Manager) from buffering or
     * caching it, so no proxy configuration is needed.
     */
    @Operation(summary = "Open the live notification stream",
            description = "Server-Sent Events. The stream stays open, so \"Try it out\" never finishes here; use the browser's EventSource instead.")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(type = "string")))
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal AppUserDetails principal, HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        return streamService.subscribe(principal.getUser());
    }

    /** {@code ?unreadOnly=&workspaceId=}; {@code ?page=&size=} pages (max 100), newest first. */
    @Operation(summary = "List my notifications, newest first")
    @GetMapping
    public PageResponse<NotificationResponse> list(@AuthenticationPrincipal AppUserDetails principal,
                                                   @RequestParam(required = false) Boolean unreadOnly,
                                                   @RequestParam(required = false) Long workspaceId,
                                                   Pageable pageable) {
        if (workspaceId != null && workspaceId <= 0) {
            throw new BadRequestException("'workspaceId' must be a positive ID.");
        }
        return notificationService.list(principal.getUser(), Boolean.TRUE.equals(unreadOnly), workspaceId,
                Pageables.withoutSort(pageable));
    }

    @Operation(summary = "Count my unread notifications")
    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal AppUserDetails principal) {
        return notificationService.unreadCount(principal.getUser());
    }

    /** Marks it read and says where to navigate; 404 when the target can no longer be seen. */
    @Operation(summary = "Mark a notification as read and get the page it points to")
    @PostMapping("/{id}/open")
    public NotificationTargetResponse open(@AuthenticationPrincipal AppUserDetails principal,
                                           @PathVariable Long id) {
        return notificationService.open(principal.getUser(), id);
    }

    @Operation(summary = "Mark all my notifications as read")
    @PostMapping("/read-all")
    public UnreadCountResponse readAll(@AuthenticationPrincipal AppUserDetails principal) {
        return notificationService.readAll(principal.getUser());
    }
}