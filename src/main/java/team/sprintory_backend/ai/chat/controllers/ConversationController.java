package team.sprintory_backend.ai.chat.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.ai.chat.dto.ChatDtos.*;
import team.sprintory_backend.ai.chat.services.ConversationService;
import team.sprintory_backend.common.dto.PageResponse;
import team.sprintory_backend.security.userdetails.AppUserDetails;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai/conversations")
@Tag(name="Assistant")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService chat;
    @GetMapping
    @Operation(summary="List your private assistant conversations")
    public PageResponse<ConversationResponse> list(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        return chat.list(user.getUser(),projectId,page,size);
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode="201", description="Created")
    @Operation(summary="Start a private assistant conversation")
    public ConversationResponse create(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId) {
        return chat.create(user.getUser(),projectId);
    }
    @PatchMapping("/{conversationId}")
    @Operation(summary="Rename your assistant conversation")
    public ConversationResponse rename(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId,
            @PathVariable UUID conversationId,@Valid @RequestBody RenameRequest request) {
        return chat.rename(user.getUser(),projectId,conversationId,request.title());
    }
    @DeleteMapping("/{conversationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="Delete your assistant conversation and messages")
    public void delete(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId,@PathVariable UUID conversationId) {
        chat.delete(user.getUser(),projectId,conversationId);
    }
    @GetMapping("/{conversationId}/messages")
    @Operation(summary="Read your saved assistant messages")
    public PageResponse<MessageResponse> messages(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId,
            @PathVariable UUID conversationId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="50") int size) {
        return chat.messages(user.getUser(),projectId,conversationId,page,size);
    }
    @PostMapping("/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode="201", description="Created")
    @Operation(summary="Ask the assistant and save the complete turn")
    public ChatTurnResponse ask(@AuthenticationPrincipal AppUserDetails user,@PathVariable long projectId,
            @PathVariable UUID conversationId,@Valid @RequestBody QuestionRequest request) {
        return chat.ask(user.getUser(),projectId,conversationId,request.message());
    }
}
