package team.sprintory_backend.ai.summary.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.*;
import team.sprintory_backend.ai.summary.services.SummaryService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai/summaries")
@Tag(name="Assistant")
@RequiredArgsConstructor
public class SummaryController {
    private final SummaryService summaries;

    @GetMapping("/{kind}")
    @Operation(summary="Read the latest shared progress summary")
    public LatestSummaryResponse latest(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,
                                       @PathVariable String kind,@RequestParam(required=false) Long sprintId) {
        return summaries.latest(principal.getUser(),projectId,Kind.parse(kind),sprintId);
    }

    @PostMapping("/{kind}/generate")
    @Operation(summary="Generate or regenerate a shared progress summary")
    public SummaryResponse generate(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,
                                    @PathVariable String kind,@RequestParam(required=false) Long sprintId) {
        return summaries.generate(principal.getUser(),projectId,Kind.parse(kind),sprintId);
    }
}
