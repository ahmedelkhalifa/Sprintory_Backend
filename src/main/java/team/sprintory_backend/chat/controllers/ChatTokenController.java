package team.sprintory_backend.chat.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.chat.dto.ChatSocketTokenResponse;
import team.sprintory_backend.security.jwt.JwtService;
import team.sprintory_backend.security.userdetails.AppUserDetails;

/** Existing HttpOnly cookie grants a separate 2-minute STOMP CONNECT credential. */
@Tag(name = "Chat")
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatTokenController {
    private final JwtService jwtService;

    @Operation(summary = "Get the 2-minute token that opens the chat WebSocket")
    @PostMapping("/socket-token")
    public ChatSocketTokenResponse issue(@AuthenticationPrincipal AppUserDetails principal) {
        return new ChatSocketTokenResponse(jwtService.generateChatSocketToken(principal.getUsername()), 120);
    }
}
