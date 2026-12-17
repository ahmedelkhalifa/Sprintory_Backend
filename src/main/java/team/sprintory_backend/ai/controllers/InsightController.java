package team.sprintory_backend.ai.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.ai.dto.InsightListResponse;
import team.sprintory_backend.ai.models.InsightType;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai/insights")
@Tag(name = "Assistant")
@RequiredArgsConstructor
public class InsightController {
    private final InsightService insights;

    @GetMapping
    @Operation(summary = "List current project insights [VIEW_WORK]")
    public InsightListResponse list(@PathVariable long projectId, @RequestParam(required = false) InsightType type,
                                    @RequestParam(defaultValue = "false") boolean dismissed,
                                    @AuthenticationPrincipal AppUserDetails principal) {
        return insights.list(principal.getUser(), projectId, type, dismissed);
    }

    @PutMapping("/{key}/dismissal")
    @Operation(summary = "Dismiss a current insight for yourself [VIEW_WORK]")
    public ResponseEntity<Void> dismiss(@PathVariable long projectId, @PathVariable String key,
                                        @AuthenticationPrincipal AppUserDetails principal) {
        insights.dismiss(principal.getUser(), projectId, key);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{key}/dismissal")
    @Operation(summary = "Undo your insight dismissal [VIEW_WORK]")
    public ResponseEntity<Void> undo(@PathVariable long projectId, @PathVariable String key,
                                     @AuthenticationPrincipal AppUserDetails principal) {
        insights.undo(principal.getUser(), projectId, key);
        return ResponseEntity.noContent().build();
    }
}
