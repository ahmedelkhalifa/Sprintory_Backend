package team.sprintory_backend.github.controllers;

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
@RestController
@RequestMapping("/api/v1/integrations/github/webhook")
@RequiredArgsConstructor
public class GitHubWebhookController {

    private final GitHubWebhookService webhooks;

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
