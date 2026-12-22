package team.sprintory_backend.chat.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import team.sprintory_backend.chat.dto.ChatChannelResponse;
import team.sprintory_backend.chat.services.ChatChannelService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

@Tag(name = "Chat")
@RestController
@RequiredArgsConstructor
public class ChatChannelController {
    private final ChatChannelService channels;

    @Operation(summary = "List project chat channels and own unread counts")
    @GetMapping("/api/v1/projects/{projectId}/chat/channels")
    public ChatChannelResponse.Channels list(@AuthenticationPrincipal AppUserDetails principal,
                                               @PathVariable Long projectId) {
        return channels.list(principal.getUser(), projectId);
    }

    @Operation(summary = "Create a project chat channel [EDIT_SETTINGS]")
    @PostMapping("/api/v1/projects/{projectId}/chat/channels")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatChannelResponse create(@AuthenticationPrincipal AppUserDetails principal,
                                      @PathVariable Long projectId, @RequestBody ChatChannelResponse.NameRequest body) {
        return channels.create(principal.getUser(), projectId, body.name());
    }

    @Operation(summary = "Rename an active chat channel [EDIT_SETTINGS]")
    @PatchMapping("/api/v1/projects/{projectId}/chat/channels/{channelId}")
    public ChatChannelResponse rename(@AuthenticationPrincipal AppUserDetails principal,
                                      @PathVariable Long projectId, @PathVariable Long channelId,
                                      @RequestBody ChatChannelResponse.NameRequest body) {
        return channels.rename(principal.getUser(), projectId, channelId, body.name());
    }

    @Operation(summary = "Archive a chat channel, keeping its history [EDIT_SETTINGS]")
    @PostMapping("/api/v1/projects/{projectId}/chat/channels/{channelId}/archive")
    public ChatChannelResponse archive(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId, @PathVariable Long channelId) {
        return channels.archive(principal.getUser(), projectId, channelId, true);
    }

    @Operation(summary = "Restore an archived chat channel [EDIT_SETTINGS]")
    @PostMapping("/api/v1/projects/{projectId}/chat/channels/{channelId}/restore")
    public ChatChannelResponse restore(@AuthenticationPrincipal AppUserDetails principal,
                                       @PathVariable Long projectId, @PathVariable Long channelId) {
        return channels.archive(principal.getUser(), projectId, channelId, false);
    }

    @Operation(summary = "Advance own channel read position")
    @PostMapping("/api/v1/projects/{projectId}/chat/channels/{channelId}/read")
    public ChatChannelResponse.ReadResponse read(@AuthenticationPrincipal AppUserDetails principal,
                                                  @PathVariable Long projectId, @PathVariable Long channelId,
                                                  @RequestBody ChatChannelResponse.ReadRequest body) {
        return channels.markRead(principal.getUser(), projectId, channelId, body.throughMessageId());
    }

    @Operation(summary = "List own project chat unread counts in a workspace")
    @GetMapping("/api/v1/chat/unread-counts")
    public ChatChannelResponse.WorkspaceUnread unread(@AuthenticationPrincipal AppUserDetails principal,
                                                       @RequestParam Long workspaceId) {
        return channels.workspaceUnread(principal.getUser(), workspaceId);
    }
}
