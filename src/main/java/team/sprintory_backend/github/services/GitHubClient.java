package team.sprintory_backend.github.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import team.sprintory_backend.github.exceptions.GitHubIntegrationException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The calls to GitHub for connecting a repository (R28, docs/integrations-docs.md §3, §9). The
 * app's settings come only from environment variables. The GitHub user token returned by
 * {@link #exchangeCode} is used for the two listings right away and never stored or logged.
 */
@Component
public class GitHubClient {

    private static final Logger log = LoggerFactory.getLogger(GitHubClient.class);

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final String TOKEN_URL = "https://github.com/login/oauth/access_token";
    private static final String API_URL = "https://api.github.com";

    /** One repository an installation of our app gives this GitHub user access to. */
    public record Repository(long installationId, long repositoryId, String fullName, boolean privateRepository) {
    }

    private final RestClient http;
    private final ObjectMapper mapper;
    private final String appSlug;
    private final String clientId;
    private final String clientSecret;

    public GitHubClient(ObjectMapper mapper,
                        @Value("${app.github.app-slug}") String appSlug,
                        @Value("${app.github.client-id}") String clientId,
                        @Value("${app.github.client-secret}") String clientSecret) {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
        requests.setReadTimeout(TIMEOUT);
        this.http = RestClient.builder().requestFactory(requests).defaultHeader("User-Agent", "Sprintory").build();
        this.mapper = mapper;
        this.appSlug = appSlug;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    /** False on a local setup without the GitHub App's environment variables. */
    public boolean isConfigured() {
        return !appSlug.isBlank() && !clientId.isBlank() && !clientSecret.isBlank();
    }

    public String installUrl() {
        return isConfigured() ? "https://github.com/apps/" + appSlug + "/installations/new" : null;
    }

    public String authorizeUrl() {
        return isConfigured() ? "https://github.com/login/oauth/authorize?client_id=" + encode(clientId) : null;
    }

    /**
     * Exchanges the callback's {@code code} for a token of this GitHub user. GitHub answers 200
     * with an {@code error} field for a used, expired or foreign code.
     */
    public String exchangeCode(String code) {
        if (!isConfigured()) {
            throw GitHubIntegrationException.authorizationFailed();
        }
        String form = "client_id=" + encode(clientId) + "&client_secret=" + encode(clientSecret)
                + "&code=" + encode(code);
        JsonNode answer = read(() -> http.post().uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).accept(MediaType.APPLICATION_JSON)
                .body(form).retrieve().body(String.class));
        JsonNode token = answer.path("access_token");
        if (!token.isString() || token.stringValue().isBlank()) {
            throw GitHubIntegrationException.authorizationFailed();
        }
        return token.stringValue();
    }

    /**
     * Every repository that is in an installation of our app and visible to this GitHub user; at
     * most 100 installations and 100 repositories each (GitHub's page size).
     */
    public List<Repository> repositoriesOf(String userToken) {
        List<Repository> repositories = new ArrayList<>();
        for (JsonNode installation : api(userToken, "/user/installations?per_page=100").path("installations")) {
            long installationId = installation.path("id").asLong(0L);
            if (installationId <= 0) {
                continue;
            }
            JsonNode page = api(userToken, "/user/installations/" + installationId + "/repositories?per_page=100");
            for (JsonNode repository : page.path("repositories")) {
                long id = repository.path("id").asLong(0L);
                JsonNode fullName = repository.path("full_name");
                if (id > 0 && fullName.isString()) {
                    repositories.add(new Repository(installationId, id, fullName.stringValue(),
                            repository.path("private").asBoolean(false)));
                }
            }
        }
        return repositories;
    }

    private JsonNode api(String userToken, String path) {
        return read(() -> http.get().uri(API_URL + path)
                .header("Authorization", "Bearer " + userToken)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .retrieve().body(String.class));
    }

    /** Network errors, error statuses and unreadable answers all give 502; never logs a body or token. */
    private JsonNode read(Supplier<String> call) {
        try {
            String body = call.get();
            return mapper.readTree(body == null ? "{}" : body);
        } catch (RestClientResponseException e) {
            log.warn("GitHub answered {}", e.getStatusCode().value());
            throw GitHubIntegrationException.unavailable();
        } catch (RestClientException | JacksonException e) {
            log.warn("GitHub could not be reached: {}", e.getClass().getSimpleName());
            throw GitHubIntegrationException.unavailable();
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
