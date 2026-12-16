package team.sprintory_backend.slack.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** External file upload transport. No automatic retries, storage lookup, or queue ownership here.
 * The caller must persist the allocation and completion marker and recheck eligibility between stages.
 * No credentials, upload URLs or provider response bodies may be logged.
 */
@Component
public final class SlackFileClient {
    private static final URI ALLOCATE = URI.create("https://slack.com/api/files.getUploadURLExternal");
    private static final URI COMPLETE = URI.create("https://slack.com/api/files.completeUploadExternal");
    private static final Set<String> AUTH_ERRORS = Set.of("invalid_auth", "invalid_token", "token_revoked", "account_inactive",
        "not_authed", "missing_scope", "not_allowed_token_type", "team_disabled");
    private static final Set<String> CHANNEL_ERRORS = Set.of("not_in_channel", "channel_not_found", "channel_is_archived",
        "is_archived", "restricted_action", "action_prohibited", "posting_to_general_channel_denied");
    private static final Set<String> FILE_ERRORS = Set.of("file_type_not_allowed", "file_upload_size_restricted",
        "file_uploads_disabled", "file_uploads_except_images_disabled", "file_too_large", "invalid_arguments", "invalid_arg_name",
        "invalid_array_arg", "invalid_file");
    private final ObjectMapper mapper;
    private final Transport transport;

    @Autowired
    public SlackFileClient(ObjectMapper mapper) {
        this(mapper, productionTransport());
    }

    // Package-private seam for deterministic tests. No network is used by those tests.
    SlackFileClient(ObjectMapper mapper, Transport transport) {
        this.mapper = mapper;
        this.transport = transport;
    }

    private static Transport productionTransport() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER).build();
        return request -> {
            if ("files.slack.com".equals(request.uri().getHost())) {
                var response = client.send(request, HttpResponse.BodyHandlers.discarding());
                return new Reply(response.statusCode(), "", response.headers().firstValue("Retry-After").orElse(""));
            }
            var response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Reply(response.statusCode(), response.body(), response.headers().firstValue("Retry-After").orElse(""));
        };
    }

    @FunctionalInterface
    interface Transport {
        Reply send(HttpRequest request) throws IOException, InterruptedException;
    }

    record Reply(int status, String body, String retryAfter) {
        @Override
        public String toString() {
            return "Slack HTTP response (" + status + ")";
        }
    }

    enum Outcome {
        OK, RETRY, RATE_LIMIT, REAUTH_REQUIRED, CHANNEL_ACCESS_REQUIRED, FAILED, UNCERTAIN
    }
    record Result(Outcome outcome, String code, long retryAfterSeconds) {
        boolean ok() {
            return outcome == Outcome.OK;
        }
    }
    // Deliberately redact URL even if a developer accidentally formats the allocation.
    record Allocation(String fileId, URI uploadUrl) {
        @Override
        public String toString() {
            return "Slack file allocation (redacted)";
        }
    }
    record Allocated(Result result, Allocation allocation) {
    }

    Allocated allocate(String token, String storedName, long storedLength) {
        if (!validBotToken(token)) {
            return new Allocated(result(Outcome.REAUTH_REQUIRED, "invalid_file_credentials"), null);
        }
        if (!validStoredName(storedName) || storedLength <= 0) {
            return new Allocated(result(Outcome.FAILED, "invalid_file_metadata"), null);
        }
        HttpRequest request = apiRequest(ALLOCATE, token, "filename=" + enc(storedName) + "&length=" + storedLength);
        try {
            Reply reply = transport.send(request);
            Result outcome = classify(reply, false);
            if (!outcome.ok()) {
                return new Allocated(outcome, null);
            }
            JsonNode json = mapper.readTree(reply.body());
            String id = json.path("file_id").stringValue();
            String url = json.path("upload_url").stringValue();
            if (!validId(id) || !validUploadUrl(url)) {
                return new Allocated(result(Outcome.FAILED, "invalid_upload_allocation"), null);
            }
            return new Allocated(outcome, new Allocation(id, URI.create(url)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Allocated(result(Outcome.RETRY, "interrupted"), null);
        } catch (Exception e) {
            return new Allocated(result(Outcome.RETRY, "allocation_transport_error"), null);
        }
    }

    /** Path must be a private, immutable spool produced by the trusted project-file storage adapter.
     * The eventual worker owns its lifecycle and enforces its size/disk budget. Never pass a user path.
     */
    Result upload(Allocation allocation, Path spool, long storedLength) {
        if (allocation == null || allocation.uploadUrl() == null || !validId(allocation.fileId()) || !validUploadUrl(allocation.uploadUrl().toString())) {
            return result(Outcome.FAILED, "invalid_upload_allocation");
        }
        try {
            if (spool == null || storedLength <= 0 || !Files.isRegularFile(spool, LinkOption.NOFOLLOW_LINKS) || Files.size(spool) != storedLength) {
                return result(Outcome.FAILED, "source_size_mismatch");
            }
            HttpRequest request = HttpRequest.newBuilder(allocation.uploadUrl()).timeout(Duration.ofMinutes(2))
            .header("Content-Type", "application/octet-stream")
            .POST(HttpRequest.BodyPublishers.ofFile(spool)).build();
            // The short-lived upload URL itself authorizes this request. Never attach the bot token.
            Reply reply = transport.send(request);
            if (reply.status() == 200) {
                return result(Outcome.OK, null);
            }
            if (reply.status() == 429) {
                return rateLimit(reply);
            }
            if (reply.status() >= 500 || reply.status() == 408 || reply.status() == 403 || reply.status() == 404 || reply.status() == 410)
            {
                return result(Outcome.RETRY, "binary_upload_retry");
            }
            return result(Outcome.FAILED, "binary_upload_rejected");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return result(Outcome.RETRY, "interrupted");
        } catch (Exception e) {
            return result(Outcome.RETRY, "binary_upload_error");
        }
    }

    /** Invoke at most once per attempt after committing the completion-in-flight marker.
     * An ambiguous result must never cause a second share. A known rate-limit rejection may be
     * scheduled again only under the queue's explicit safe-retry rules.
     */
    Result complete(String token, String fileId, String channelId) {
        if (!validBotToken(token)) {
            return result(Outcome.REAUTH_REQUIRED, "invalid_file_credentials");
        }
        if (!validId(fileId) || !validId(channelId)) {
            return result(Outcome.FAILED, "invalid_completion_destination");
        }
        try {
            String fileList = mapper.writeValueAsString(java.util.List.of(Map.of("id", fileId)));
            HttpRequest request = apiRequest(COMPLETE, token, "files=" + enc(fileList) + "&channel_id=" + enc(channelId));
            Reply reply = transport.send(request);
            Result outcome = classify(reply, true);
            if (!outcome.ok()) {
                return outcome;
            }
            JsonNode files = mapper.readTree(reply.body()).path("files");
            if (!files.isArray() || files.size() != 1 || !fileId.equals(files.get(0).path("id").stringValue()))
            {
                return result(Outcome.UNCERTAIN, "completion_unconfirmed");
            }
            return outcome;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return result(Outcome.UNCERTAIN, "completion_interrupted");
        } catch (Exception e) {
            return result(Outcome.UNCERTAIN, "completion_unconfirmed");
        }
    }

    private Result classify(Reply reply, boolean completing) {
        if (reply.status() == 429) {
            return rateLimit(reply);
        }
        if (reply.status() >= 500 || reply.status() == 408)
        {
            return result(completing ?  Outcome.UNCERTAIN : Outcome.RETRY, "provider_unavailable");
        }
        if (reply.status() != 200)
        {
            return result(completing ?  Outcome.UNCERTAIN : Outcome.FAILED, "provider_http_error");
        }
        try {
            JsonNode json = mapper.readTree(reply.body());
            if (json.path("ok").isBoolean() && json.path("ok").asBoolean(false)) {
                return result(Outcome.OK, null);
            }
            if (!json.path("ok").isBoolean()) {
                return result(completing ?  Outcome.UNCERTAIN : Outcome.RETRY, "invalid_provider_response");
            }
            String error = json.path("error").stringValue();
            if (error == null) {
                return result(completing ?  Outcome.UNCERTAIN : Outcome.RETRY, "invalid_provider_response");
            }
            if (AUTH_ERRORS.contains(error)) {
                return result(Outcome.REAUTH_REQUIRED, "file_credentials_rejected");
            }
            if (CHANNEL_ERRORS.contains(error)) {
                return result(Outcome.CHANNEL_ACCESS_REQUIRED, "file_channel_rejected");
            }
            if (FILE_ERRORS.contains(error)) {
                return result(Outcome.FAILED, "file_rejected");
            }
            if ("ratelimited".equals(error) || "rate_limited".equals(error)) {
                return rateLimit(reply);
            }
            // Unknown completion failures may have succeeded before the provider reported an error.
            return result(completing ?  Outcome.UNCERTAIN : Outcome.RETRY, "provider_unconfirmed");
        } catch (Exception e) {
            return result(completing ?  Outcome.UNCERTAIN : Outcome.RETRY, "invalid_provider_response");
        }
    }

    static boolean validUploadUrl(String value) {
        try {
            URI uri = URI.create(value);
            return value.length() <= 4096 && "https".equals(uri.getScheme()) && "files.slack.com".equals(uri.getHost()) && uri.getUserInfo() == null && uri.getPort() == -1 && uri.getFragment() == null && uri.getRawPath() != null && uri.getRawPath().matches("/upload/v1/[A-Za-z0-9_/-]+") && !uri.getRawPath().endsWith("/");
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean validBotToken(String value) {
        // Current contract deliberately excludes token rotation and user tokens.
        return value != null && value.length() <= 4096 && value.matches("xoxb-[A-Za-z0-9_-]+");
    }

    static boolean validId(String value) {
        return value != null && value.matches("[A-Za-z0-9]{1,100}");
    }

    private static boolean validStoredName(String name) {
        return name != null && !name.isBlank() && name.length() <= 255 && !name.equals(".") && !name.equals("..") && !name.contains("/") && !name.contains("\\") && !name.matches("(?s).*[\\p{Cc}\\p{Cf}].*");
    }

    private static HttpRequest apiRequest(URI uri, String token, String form) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + token)
        .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static Result result(Outcome outcome, String code) {
        return new Result(outcome, code, 0);
    }

    private static Result rateLimit(Reply r) {
        long seconds = 60;
        try {
            seconds = Math.max(1, Math.min(31_536_000L, Long.parseLong(r.retryAfter())));
        } catch (RuntimeException ignored) {
        }
        return new Result(Outcome.RATE_LIMIT, "rate_limited", seconds);
    }
}
