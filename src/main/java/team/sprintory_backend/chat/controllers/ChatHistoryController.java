package team.sprintory_backend.chat.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.chat.dto.ChatHistoryResponse;
import team.sprintory_backend.chat.dto.ChatMessageResponse;
import team.sprintory_backend.chat.services.ChatService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@Tag(name = "Chat")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/chat")
@RequiredArgsConstructor
public class ChatHistoryController {
    private final ChatService chatService;

    @Operation(summary = "List chat messages, going back from the newest")
    @GetMapping("/messages")
    public ChatHistoryResponse history(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId,
                                       @RequestParam(required = false) Long before,
                                       @RequestParam(defaultValue = "50") int limit) {
        return chatService.history(principal.getUser(), projectId, before, limit);
    }

    @Operation(summary = "List channel messages or anchor history at a message")
    @GetMapping("/channels/{channelId}/messages")
    public ChatHistoryResponse channelHistory(@AuthenticationPrincipal AppUserDetails principal,
                                              @PathVariable Long projectId, @PathVariable Long channelId,
                                              @RequestParam(required = false) Long before,
                                              @RequestParam(required = false) Long at,
                                              @RequestParam(defaultValue = "50") int limit) {
        return chatService.history(principal.getUser(), projectId, channelId, before, at, limit);
    }

    @Operation(summary = "Get a channel message")
    @GetMapping("/channels/{channelId}/messages/{messageId}")
    public ChatMessageResponse message(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId, @PathVariable Long channelId,
                                       @PathVariable Long messageId) {
        return chatService.get(principal.getUser(), projectId, channelId, messageId);
    }
}
