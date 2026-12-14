package team.sprintory_backend.slack;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/integrations/slack")
@RequiredArgsConstructor
public class SlackController {
    private final SlackService service;
    public record Callback(@NotBlank @Size(max=2048) String code,@NotBlank @Size(max=128) String state) {}
    public record Cancel(@NotBlank @Size(max=128) String state) {}
    public record SwitchRequest(@NotNull Boolean sprintEvents,@NotNull Boolean taskDone,@NotNull Boolean projectLifecycle,@NotNull Boolean taskCreatedAssigned,@NotNull Boolean includeSubtasks) {}
    @GetMapping public SlackService.Settings settings(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId){return service.settings(principal.getUser(),projectId);}
    @PostMapping("/authorize") public SlackService.Authorization authorize(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId){return service.authorize(principal.getUser(),projectId);}
    @PostMapping("/callback") public SlackStore.Channel callback(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@Valid @RequestBody Callback request){return service.callback(principal.getUser(),projectId,request.state,request.code);}
    @PostMapping("/cancel") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancel(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@Valid @RequestBody Cancel request){service.cancel(principal.getUser(),projectId,request.state);}
    @PatchMapping("/channels/{id}") public SlackStore.Channel switches(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id,@Valid @RequestBody SwitchRequest r){return service.switches(principal.getUser(),projectId,id,new SlackStore.Switches(r.sprintEvents,r.taskDone,r.projectLifecycle,r.taskCreatedAssigned,r.includeSubtasks));}
    @DeleteMapping("/channels/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void disconnect(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id){service.disconnect(principal.getUser(),projectId,id);}
    @PostMapping("/channels/{id}/test") @ResponseStatus(HttpStatus.NO_CONTENT) public void test(@AuthenticationPrincipal AppUserDetails principal,@PathVariable long projectId,@PathVariable long id){service.test(principal.getUser(),projectId,id);}
}
