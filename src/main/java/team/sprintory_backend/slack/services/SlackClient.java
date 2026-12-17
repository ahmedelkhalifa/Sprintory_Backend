package team.sprintory_backend.slack.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import team.sprintory_backend.slack.exceptions.SlackException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/** No response body or transport exception is ever exposed or logged. */
@Component
public class SlackClient {
    private static final Set<String> BROKEN = Set.of("no_service", "no_service_id", "no_active_hooks", "invalid_token",
        "channel_not_found", "channel_is_archived", "action_prohibited", "posting_to_general_channel_denied", "team_disabled",
        "invalid_auth", "token_revoked", "account_inactive");
    private final String clientId, clientSecret, redirect;
    private final SlackCrypto crypto;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    public SlackClient(ObjectMapper mapper, SlackCrypto crypto, @Value("${app.slack.client-id:}") String clientId,
        @Value("${app.slack.client-secret:}") String clientSecret, @Value("${app.frontend-url}") String frontend) {
        this.mapper = mapper;
        this.crypto = crypto;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirect = frontend.replaceAll("/+$", "") + "/integrations/slack/callback";
    }

    boolean configured() {
        return crypto.configured() && !clientId.isBlank() && !clientSecret.isBlank() && validRedirect(redirect);
    }

    static boolean validRedirect(String url) {
        try {
            URI u = URI.create(url);
            return "https".equals(u.getScheme()) && u.getHost() != null && u.getUserInfo() == null && u.getQuery() == null && u.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    String authorize(String state) {
        if (!configured()) {
            throw SlackException.unavailable();
        }
        return "https://slack.com/oauth/v2/authorize?client_id=" + enc(clientId) + "&scope=incoming-webhook%2Cfiles%3Awrite&redirect_uri=" + enc(redirect) + "&state=" + enc(state);
    }
    // Deliberately not a record: a generated toString would expose the webhook.
    @lombok.Getter
    public static final class Installation {
        final String teamId, teamName, channelId, channelName, webhook, configuration, botToken;
        Installation(String teamId, String teamName, String channelId, String channelName, String webhook, String configuration) {
            this(teamId, teamName, channelId, channelName, webhook, configuration, null);
        }
        Installation(String teamId, String teamName, String channelId, String channelName, String webhook, String configuration,
            String botToken) {
            this.teamId = teamId;
            this.teamName = teamName;
            this.channelId = channelId;
            this.channelName = channelName;
            this.webhook = webhook;
            this.configuration = configuration;
            this.botToken = SlackFileClient.validBotToken(botToken) ?  botToken:null;
        }
        @Override
        public String toString() {
            return "Slack installation (redacted)";
        }
    }
    Installation exchange(String code) {
        if (!configured()) {
            throw SlackException.unavailable();
        }
        String form = "client_id=" + enc(clientId) + "&client_secret=" + enc(clientSecret) + "&code=" + enc(code) + "&redirect_uri=" + enc(redirect);
        HttpResponse<String> response;
        try {
            response = http.send(HttpRequest.newBuilder(URI.create("https://slack.com/api/oauth.v2.access")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build(),
                HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw SlackException.upstream();
        } catch (Exception e) {
            throw SlackException.upstream();
        }
        if (response.statusCode() >= 500 || response.statusCode() == 429) {
            throw SlackException.upstream();
        }
        if (response.statusCode() != 200) {
            throw SlackException.authorization();
        }
        return parseInstallation(response.body());
    }
    Installation parseInstallation(String body) {
        try {
            JsonNode root = mapper.readTree(body);
            if (!root.path("ok").asBoolean(false)) {
                throw SlackException.authorization();
            }
            JsonNode team = root.path("team"), hook = root.path("incoming_webhook");
            String teamId = required(team, "id", 100), channelId = required(hook, "channel_id", 100), url = required(hook,
                "url", 1000);
            if (!teamId.matches("[A-Za-z0-9]+") || !channelId.matches("[A-Za-z0-9]+") || !validWebhook(url)) {
                throw SlackException.authorization();
            }
            String configuration = hook.path("configuration_url").stringValue(null);
            return new Installation(teamId, SlackMessages.safe(required(team, "name", 255)), channelId,
                SlackMessages.safe(required(hook, "channel", 255)), url, validConfiguration(configuration) ?  configuration:null,
                fileToken(root));
        } catch (Exception e) {
            throw SlackException.authorization();
        }
    }

    private static String fileToken(JsonNode root) {
        String scope = root.path("scope").stringValue(null);
        String token = root.path("access_token").stringValue(null);
        if (!"bot".equals(root.path("token_type").stringValue(null)) || scope == null || !SlackFileClient.validBotToken(token)) {
            return null;
        }
        boolean granted = java.util.Arrays.stream(scope.split(",")).map(String::strip).anyMatch("files:write"::equals);
        // Rotating installations are not supported; a short-lived access token is not a durable credential.
        return granted && root.path("refresh_token").isMissingNode() && root.path("expires_in").isMissingNode() ?  token:null;
    }

    private static String required(JsonNode node, String key, int max) {
        String s = node.path(key).stringValue();
        if (s == null || s.isBlank() || s.length()>max) {
            throw SlackException.authorization();
        }
        return s;
    }

    static boolean validWebhook(String url) {
        try {
            URI u = URI.create(url);
            return "https".equals(u.getScheme()) && "hooks.slack.com".equals(u.getHost()) && u.getPort() == -1 && u.getUserInfo() == null && u.getQuery() == null && u.getFragment() == null && u.getRawPath().matches("/services/[A-Za-z0-9]+/[A-Za-z0-9]+/[A-Za-z0-9_-]+");
        } catch (Exception e) {
            return false;
        }
    }

    static boolean validConfiguration(String url) {
        try {
            URI u = URI.create(url);
            String host = u.getHost();
            return "https".equals(u.getScheme()) && host != null && host.endsWith(".slack.com") && !host.equals("hooks.slack.com") && u.getUserInfo() == null && u.getPort() == -1 && u.getQuery() == null && u.getFragment() == null && u.getRawPath().matches("/services/[A-Za-z0-9]+/?");
        } catch (Exception e) {
            return false;
        }
    }

    public enum Outcome {
        SENT, RETRY, RATE_LIMIT, BROKEN, FAILED
    }

    public record Result(Outcome outcome, String error, long retryAfter) {
    }
    Result send(String webhook, String payload) {
        if (!validWebhook(webhook)) {
            return new Result(Outcome.BROKEN, "invalid_webhook", 0);
        }
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(webhook)).timeout(Duration.ofSeconds(10)).header("Content-Type",
                "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build(), HttpResponse.BodyHandlers.ofString());
            return classify(r.statusCode(), r.body(), r.headers().firstValue("Retry-After").orElse(""));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Outcome.RETRY, "interrupted", 0);
        } catch (Exception e) {
            return new Result(Outcome.RETRY, "transport_error", 0);
        }
    }

    static Result classify(int status, String body, String retry) {
        String error = body == null ? "":body.strip().toLowerCase(Locale.ROOT);
        if (status == 200 && error.equals("ok")) {
            return new Result(Outcome.SENT, null, 0);
        }
        if (status == 429) {
            long seconds = 1;
            try {
                seconds = Math.max(1, Math.min(31_536_000L, Long.parseLong(retry)));
            } catch (NumberFormatException ignored) {
            }
            return new Result(Outcome.RATE_LIMIT, "rate_limited", seconds);
        }
        if (status >= 500 || status == 408) {
            return new Result(Outcome.RETRY, "upstream_error", 0);
        }
        if (BROKEN.contains(error) || status == 404 || status == 410) {
            return new Result(Outcome.BROKEN, BROKEN.contains(error) ?  error:"webhook_gone", 0);
        }
        return new Result(Outcome.FAILED, "message_rejected", 0);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
