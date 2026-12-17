package team.sprintory_backend.slack.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.security.userdetails.AppUserDetails;
import team.sprintory_backend.slack.dto.SlackAuthorization;
import team.sprintory_backend.slack.dto.SlackCallbackRequest;
import team.sprintory_backend.slack.dto.SlackCancelRequest;
import team.sprintory_backend.slack.dto.SlackChannel;
import team.sprintory_backend.slack.dto.SlackSettings;
import team.sprintory_backend.slack.dto.SlackSwitchRequest;
import team.sprintory_backend.slack.dto.SlackSwitches;
import team.sprintory_backend.slack.services.SlackService;

@Tag(name = "Slack integration")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/integrations/slack")
@RequiredArgsConstructor
public class SlackController {
    private final SlackService service;
    @Operation(summary = "List connected Slack channels and switches")
    @GetMapping
    public SlackSettings settings(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId) {
        return service.settings(principal.getUser(), projectId);
    }

    @Operation(summary = "Start Slack authorization [integration manager]")
    @PostMapping("/authorize")
    public SlackAuthorization authorize(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId) {
        return service.authorize(principal.getUser(), projectId);
    }

    @Operation(summary = "Complete Slack authorization [integration manager]")
    @PostMapping("/callback")
    public SlackChannel callback(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId,
        @Valid @RequestBody SlackCallbackRequest request) {
        return service.callback(principal.getUser(), projectId, request.state(), request.code());
    }

    @Operation(summary = "Cancel Slack authorization [integration manager]")
    @PostMapping("/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId, @Valid @RequestBody SlackCancelRequest request) {
        service.cancel(principal.getUser(), projectId, request.state());
    }

    @Operation(summary = "Update Slack channel switches [integration manager]")
    @PatchMapping("/channels/{id}")
    public SlackChannel switches(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId,
        @PathVariable long id, @Valid @RequestBody SlackSwitchRequest r) {
        return service.switches(principal.getUser(), projectId, id, new SlackSwitches(r.sprintEvents, r.taskDone,
            r.projectLifecycle, r.taskCreatedAssigned, r.includeSubtasks), r.getFileSync());
    }

    @Operation(summary = "Disconnect a Slack channel [integration manager]")
    @DeleteMapping("/channels/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId, @PathVariable long id) {
        service.disconnect(principal.getUser(), projectId, id);
    }

    @Operation(summary = "Send a Slack webhook test message [integration manager]")
    @PostMapping("/channels/{id}/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void test(@AuthenticationPrincipal AppUserDetails principal, @PathVariable long projectId, @PathVariable long id) {
        service.test(principal.getUser(), projectId, id);
    }
}
