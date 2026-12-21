package team.sprintory_backend.ai.agent.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.ai.agent.dto.ApplyProposalRequest;
import team.sprintory_backend.ai.agent.dto.CreateProposalRequest;
import team.sprintory_backend.ai.agent.dto.ProposalResponse;
import team.sprintory_backend.ai.agent.proposals.InsightProposals;
import team.sprintory_backend.ai.agent.proposals.ProposalService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.UUID;

/** The assistant's proposals (PMP-200, docs/ai-docs.md §15). */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai/proposals")
@Tag(name = "Assistant")
@RequiredArgsConstructor
public class ProposalController {

    private final ProposalService proposals;
    private final InsightProposals insightProposals;

    @PostMapping
    @Operation(summary = "Turn an insight's suggested action into a proposal [EDIT_TASKS or MANAGE_BACKLOG]")
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    public ResponseEntity<ProposalResponse> create(@PathVariable Long projectId,
                                                   @Valid @RequestBody CreateProposalRequest request,
                                                   @AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(insightProposals.create(principal.getUser(), projectId, request));
    }

    @GetMapping("/{proposalId}")
    @Operation(summary = "Get one of your own proposals [its user]")
    public ProposalResponse get(@PathVariable Long projectId, @PathVariable UUID proposalId,
                                @AuthenticationPrincipal AppUserDetails principal) {
        return proposals.get(principal.getUser(), projectId, proposalId);
    }

    /** A refused change is also 200: the returned proposal is then FAILED, with the reason. */
    @PostMapping("/{proposalId}/apply")
    @Operation(summary = "Apply a proposal, or only its chosen items [its user, with the action's permission]")
    public ProposalResponse apply(@PathVariable Long projectId, @PathVariable UUID proposalId,
                                  @RequestBody(required = false) ApplyProposalRequest request,
                                  @AuthenticationPrincipal AppUserDetails principal) {
        return proposals.apply(principal.getUser(), projectId, proposalId,
                request == null ? new ApplyProposalRequest(null, null, null) : request);
    }

    @PostMapping("/{proposalId}/cancel")
    @Operation(summary = "Cancel a pending proposal [its user]")
    public ProposalResponse cancel(@PathVariable Long projectId, @PathVariable UUID proposalId,
                                   @AuthenticationPrincipal AppUserDetails principal) {
        return proposals.cancel(principal.getUser(), projectId, proposalId);
    }
}
