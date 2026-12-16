package team.sprintory_backend.project.live;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@Tag(name = "Board columns")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/work-stream")
@RequiredArgsConstructor
public class ProjectWorkStreamController {
    private final ProjectWorkStreams streams;

    @Operation(summary = "Open the board/backlog invalidation stream [VIEW_WORK]",
            description = "See realtime-work-docs.md. Server-sent events; use EventSource, not Try it out.")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(type = "string")))
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable Long projectId, @AuthenticationPrincipal AppUserDetails principal,
                             HttpServletResponse response) {
        SseEmitter emitter = streams.subscribe(projectId, principal.getUser().getId());
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        return emitter;
    }
}
