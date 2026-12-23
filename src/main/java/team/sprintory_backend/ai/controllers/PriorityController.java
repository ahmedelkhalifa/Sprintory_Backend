package team.sprintory_backend.ai.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.ai.dto.PriorityOrderResponse;
import team.sprintory_backend.ai.dto.SuggestedPriorityResponse;
import team.sprintory_backend.ai.services.InsightService;
import team.sprintory_backend.ai.services.PriorityOrderService;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.Locale;

/** Suggested task priorities (PMP-197, docs/ai-docs.md §12). */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai/priorities")
@Tag(name = "Assistant")
@RequiredArgsConstructor
public class PriorityController {
    private final InsightService insights;
    private final PriorityOrderService orders;

    @GetMapping
    @Operation(summary = "List open tasks in the suggested order, or only those that should be raised [VIEW_WORK]")
    public PageResponse<SuggestedPriorityResponse> list(@PathVariable long projectId,
                                                        @RequestParam(defaultValue = "mismatches") String filter,
                                                        @AuthenticationPrincipal AppUserDetails principal,
                                                        Pageable pageable) {
        boolean mismatchesOnly = switch (filter.toLowerCase(Locale.ROOT)) {
            case "mismatches" -> true;
            case "all" -> false;
            default -> throw new BadRequestException("Invalid 'filter': use mismatches or all.");
        };
        return insights.priorities(principal.getUser(), projectId, mismatchesOnly, pageable);
    }

    @GetMapping("/ai-order")
    @Operation(summary = "Order the top 30 open tasks with the assistant's judgement, or the score order when it cannot [VIEW_WORK]")
    public PriorityOrderResponse aiOrder(@PathVariable long projectId,
                                         @RequestParam(defaultValue = "false") boolean mine,
                                         @AuthenticationPrincipal AppUserDetails principal) {
        return orders.order(principal.getUser(), projectId, mine);
    }
}
