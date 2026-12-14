package team.sprintory_backend.github.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team.sprintory_backend.github.services.GitHubWebhookService;

/**
 * Called by GitHub only, never by the frontend (R28, docs/integrations-docs.md §4.1). No login:
 * the HMAC signature is the authentication. The body is taken as raw bytes, because the signature
 * covers exactly those bytes; parsing first would change them.
 */
@Tag(name = "GitHub integration")
@SecurityRequirements
@RestController
@RequestMapping("/api/v1/integrations/github/webhook")
@RequiredArgsConstructor
public class GitHubWebhookController {

    private final GitHubWebhookService webhooks;

    @Operation(summary = "Receive a GitHub webhook delivery (GitHub only)",
            description = "Cannot be tried here: every delivery must carry a signature made with the webhook secret.")
    @ApiResponse(responseCode = "202", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<Void> receive(
            @RequestHeader(name = "X-GitHub-Event", required = false) String event,
            @RequestHeader(name = "X-GitHub-Delivery", required = false) String deliveryId,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody(required = false) byte[] body) {
        return webhooks.receive(event, deliveryId, signature, body)
                ? ResponseEntity.accepted().build()
                : ResponseEntity.noContent().build();
    }
}
