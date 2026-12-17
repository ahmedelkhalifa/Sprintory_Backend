package team.sprintory_backend.slack.services;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static team.sprintory_backend.slack.services.SlackFileClient.Outcome.*;

class SlackFileClientTest {
    private static final String TOKEN = "xoxb-test-token";
    private static final String URL = "https://files.slack.com/upload/v1/test-secret";
    @TempDir Path temp;

    @Test void threeStagesUseOnlyExpectedHostsAndNoTokenOnBinaryTransfer() throws IOException {
        var requests = new ArrayList<HttpRequest>();
        var responses = new ArrayList<>(List.of(
                reply(200, "{\"ok\":true,\"file_id\":\"F123\",\"upload_url\":\"" + URL + "\"}"),
                reply(200, "OK"), reply(200, "{\"ok\":true,\"files\":[{\"id\":\"F123\"}]}")));
        var client = new SlackFileClient(new ObjectMapper(), request -> {
            requests.add(request); return responses.remove(0);
        });
        var allocated = client.allocate(TOKEN, "report.pdf", 3);
        assertEquals(OK, allocated.result().outcome());
        assertEquals("F123", allocated.allocation().fileId());
        assertFalse(allocated.toString().contains(URL));
        Path file = Files.write(temp.resolve("spool"), new byte[]{1, 2, 3});
        assertEquals(OK, client.upload(allocated.allocation(), file, 3).outcome());
        assertEquals(OK, client.complete(TOKEN, "F123", "C456").outcome());
        assertEquals(3, requests.size());
        assertEquals("https://slack.com/api/files.getUploadURLExternal", requests.get(0).uri().toString());
        assertEquals(URL, requests.get(1).uri().toString());
        assertEquals("https://slack.com/api/files.completeUploadExternal", requests.get(2).uri().toString());
        assertEquals("Bearer " + TOKEN, requests.get(0).headers().firstValue("Authorization").orElseThrow());
        assertTrue(requests.get(1).headers().firstValue("Authorization").isEmpty());
        assertEquals(3, requests.get(1).bodyPublisher().orElseThrow().contentLength());
        assertEquals("Bearer " + TOKEN, requests.get(2).headers().firstValue("Authorization").orElseThrow());
    }

    @Test void rejectsInvalidUrlsAndSourceLengthBeforeAnyNetworkCall() throws IOException {
        var client = new SlackFileClient(new ObjectMapper(), request -> { fail("Unexpected network call"); return null; });
        for (String url : List.of("http://files.slack.com/upload/v1/abc", "https://files.slack.com.evil.invalid/upload/v1/abc",
                "https://files.slack.com@evil.invalid/upload/v1/abc", "https://files.slack.com:444/upload/v1/abc",
                "https://files.slack.com/upload/v1/../secret", "https://files.slack.com/upload/v1/abc#secret")) {
            assertFalse(SlackFileClient.validUploadUrl(url));
            assertEquals(FAILED, client.upload(new SlackFileClient.Allocation("F123", URI.create(url)), null, 1).outcome());
        }
        assertTrue(SlackFileClient.validUploadUrl(URL));
        Path file = Files.write(temp.resolve("spool"), new byte[]{1});
        assertEquals(FAILED, client.upload(new SlackFileClient.Allocation("F123", URI.create(URL)), file, 2).outcome());
        assertEquals(REAUTH_REQUIRED, client.allocate("xoxp-user-token", "a.pdf", 1).result().outcome());
        assertEquals(FAILED, client.allocate(TOKEN, "../a.pdf", 1).result().outcome());
        assertEquals(FAILED, client.complete(TOKEN, "F123", "").outcome());
    }

    @Test void distinguishesKnownProviderRejectionsFromAmbiguousCompletion() {
        assertEquals(REAUTH_REQUIRED, completing(200, "{\"ok\":false,\"error\":\"missing_scope\"}").outcome());
        assertEquals(CHANNEL_ACCESS_REQUIRED, completing(200, "{\"ok\":false,\"error\":\"not_in_channel\"}").outcome());
        assertEquals(FAILED, completing(200, "{\"ok\":false,\"error\":\"file_type_not_allowed\"}").outcome());
        assertEquals(UNCERTAIN, completing(503, "raw secret").outcome());
        assertEquals(UNCERTAIN, completing(200, "not JSON").outcome());
        assertEquals(UNCERTAIN, completing(200, "{\"ok\":true,\"files\":[{\"id\":\"F999\"}]}").outcome());
        assertEquals(UNCERTAIN, completing(200, "{\"ok\":false,\"error\":\"fatal_error\"}").outcome());
        var rate = new SlackFileClient(new ObjectMapper(), request -> new SlackFileClient.Reply(429, "secret", "120"));
        assertEquals(RATE_LIMIT, rate.complete(TOKEN, "F123", "C456").outcome());
        assertEquals(120, rate.complete(TOKEN, "F123", "C456").retryAfterSeconds());
        var timeout = new SlackFileClient(new ObjectMapper(), request -> { throw new IOException("raw secret"); });
        assertEquals(RETRY, timeout.allocate(TOKEN, "a.pdf", 1).result().outcome());
        var uncertain = timeout.complete(TOKEN, "F123", "C456");
        assertEquals(UNCERTAIN, uncertain.outcome());
        assertFalse(uncertain.toString().contains("raw secret"));
    }

    @Test void rejectsSuccessfulAllocationWithUnexpectedHost() {
        var client = new SlackFileClient(new ObjectMapper(), request -> reply(200,
                "{\"ok\":true,\"file_id\":\"F123\",\"upload_url\":\"https://example.invalid/upload/v1/a\"}"));
        var outcome = client.allocate(TOKEN, "a.pdf", 1);
        assertEquals(FAILED, outcome.result().outcome());
        assertNull(outcome.allocation());
    }

    private static SlackFileClient.Result completing(int status, String body) {
        return new SlackFileClient(new ObjectMapper(), request -> reply(status, body)).complete(TOKEN, "F123", "C456");
    }
    private static SlackFileClient.Reply reply(int status, String body) { return new SlackFileClient.Reply(status, body, ""); }
}
