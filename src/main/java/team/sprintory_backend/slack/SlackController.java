package team.sprintory_backend.slack;

import jakarta.validation.Valid;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@Tag(name = "Slack integration")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/integrations/slack")
@RequiredArgsConstructor
public class SlackController {
    private final SlackService service;
    public record Callback(@NotBlank @Size(max=2048) String code,@NotBlank @Size(max=128) String state) {}
    public record Cancel(@NotBlank @Size(max=128) String state) {}
    public static final class SwitchRequest {
        @NotNull public Boolean sprintEvents;
        @NotNull public Boolean taskDone;
        @NotNull public Boolean projectLifecycle;
        @NotNull public Boolean taskCreatedAssigned;
        @NotNull public Boolean includeSubtasks;
        private Boolean fileSync;
        public Boolean getFileSync(){return fileSync;}
        // Missing preserves the previous switch. Explicit JSON null is invalid.
        @JsonSetter(nulls=Nulls.FAIL)
        public void setFileSync(Boolean fileSync){this.fileSync=fileSync;}
    }
    @Operation(summary = "List connected Slack channels and switches")
    @GetMapping public SlackService.Settings settings(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId){return service.settings(principal.getUser(),projectId);}
    @Operation(summary = "Start Slack authorization [integration manager]")
    @PostMapping("/authorize") public SlackService.Authorization authorize(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId){return service.authorize(principal.getUser(),projectId);}
    @Operation(summary = "Complete Slack authorization [integration manager]")
    @PostMapping("/callback") public SlackStore.Channel callback(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@Valid @RequestBody Callback request){return service.callback(principal.getUser(),projectId,request.state,request.code);}
    @Operation(summary = "Cancel Slack authorization [integration manager]")
    @PostMapping("/cancel") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancel(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@Valid @RequestBody Cancel request){service.cancel(principal.getUser(),projectId,request.state);}
    @Operation(summary = "Update Slack channel switches [integration manager]")
    @PatchMapping("/channels/{id}") public SlackStore.Channel switches(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id,@Valid @RequestBody SwitchRequest r){return service.switches(principal.getUser(),projectId,id,new SlackStore.Switches(r.sprintEvents,r.taskDone,r.projectLifecycle,r.taskCreatedAssigned,r.includeSubtasks),r.getFileSync());}
    @Operation(summary = "Disconnect a Slack channel [integration manager]")
    @DeleteMapping("/channels/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void disconnect(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id){service.disconnect(principal.getUser(),projectId,id);}
    @Operation(summary = "Send a Slack webhook test message [integration manager]")
    @PostMapping("/channels/{id}/test") @ResponseStatus(HttpStatus.NO_CONTENT) public void test(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id){service.test(principal.getUser(),projectId,id);}
}
