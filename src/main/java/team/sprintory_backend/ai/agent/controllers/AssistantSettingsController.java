package team.sprintory_backend.ai.agent.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.ai.agent.dto.AssistantSettingsResponse;
import team.sprintory_backend.ai.agent.dto.AssistantUsageResponse;
import team.sprintory_backend.ai.agent.dto.UpdateAssistantSettingsRequest;
import team.sprintory_backend.ai.agent.services.AssistantSettingsService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/assistant")
@Tag(name = "Assistant")
@RequiredArgsConstructor
public class AssistantSettingsController {

    private final AssistantSettingsService settings;

    @GetMapping
    @Operation(summary = "Get the workspace's assistant settings and this month's use [workspace admin]")
    public AssistantSettingsResponse get(@PathVariable Long workspaceId,
                                         @AuthenticationPrincipal AppUserDetails principal) {
        return settings.get(principal.getUser(), workspaceId);
    }

    @PutMapping
    @Operation(summary = "Turn the assistant on or off and set its monthly token limit [workspace admin]")
    public AssistantSettingsResponse update(@PathVariable Long workspaceId,
                                            @Valid @RequestBody UpdateAssistantSettingsRequest request,
                                            @AuthenticationPrincipal AppUserDetails principal) {
        return settings.update(principal.getUser(), workspaceId, request);
    }

    @GetMapping("/usage")
    @Operation(summary = "This month's assistant use by project and by person [workspace admin]")
    public AssistantUsageResponse usage(@PathVariable Long workspaceId,
                                        @AuthenticationPrincipal AppUserDetails principal) {
        return settings.usage(principal.getUser(), workspaceId);
    }
}
