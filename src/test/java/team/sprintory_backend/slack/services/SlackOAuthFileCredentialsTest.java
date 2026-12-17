package team.sprintory_backend.slack.services;

import team.sprintory_backend.slack.dto.SlackSwitchRequest;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class SlackOAuthFileCredentialsTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final SlackClient client = new SlackClient(mapper,
            new SlackCrypto("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="),
            "client", "secret", "https://sprintory.example");

    private String installation(String scope, String type, String token, String extra) {
        return """
            {"ok":true,"team":{"id":"T1","name":"Team"},
             "incoming_webhook":{"channel_id":"C1","channel":"#test",
                "url":"https://hooks.slack.com/services/T1/B1/webhookSecret"},
             "scope":"%s","token_type":"%s","access_token":"%s"%s}
            """.formatted(scope,type,token,extra);
    }

    @Test void authorizationRequestsOnlyWebhookAndFileWrite() {
        assertTrue(client.authorize("state").contains("scope=incoming-webhook%2Cfiles%3Awrite&"));
    }
    @Test void onlyNonRotatingBotFileCredentialsAreKept() {
        var ready=client.parseInstallation(installation("incoming-webhook,files:write","bot","xoxb-example", ""));
        assertEquals("xoxb-example",ready.botToken);
        assertFalse(ready.toString().contains("xoxb-example"));
        assertFalse(ready.toString().contains("webhookSecret"));
        assertNull(client.parseInstallation(installation("incoming-webhook","bot","xoxb-example", "")).botToken);
        assertNull(client.parseInstallation(installation("files:write-other","bot","xoxb-example", "")).botToken);
        assertNull(client.parseInstallation(installation("files:write","user","xoxb-example", "")).botToken);
        assertNull(client.parseInstallation(installation("files:write","bot","xoxp-example", "")).botToken);
        assertNull(client.parseInstallation(installation("files:write","bot","xoxb-example", ",\"expires_in\":3600")).botToken);
        assertNull(client.parseInstallation(installation("files:write","bot","xoxb-example", ",\"refresh_token\":\"secret\"")).botToken);
    }
    @Test void optionalFileSwitchDistinguishesAbsentNullAndFalse() {
        var absent=mapper.readValue("{}",SlackSwitchRequest.class);
        assertNull(absent.getFileSync());
        assertEquals(Boolean.FALSE,mapper.readValue("{\"fileSync\":false}",SlackSwitchRequest.class).getFileSync());
        assertEquals(Boolean.TRUE,mapper.readValue("{\"fileSync\":true}",SlackSwitchRequest.class).getFileSync());
        assertThrows(tools.jackson.core.JacksonException.class,
                ()->mapper.readValue("{\"fileSync\":null}",SlackSwitchRequest.class));
    }
}
