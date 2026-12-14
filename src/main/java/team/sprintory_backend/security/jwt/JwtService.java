package team.sprintory_backend.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
public class JwtService {
    private final SecretKey key;
    private final long accessExpirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-expiration-ms}") long accessExpirationMs) {
        // HS256 requires a >= 256-bit key; a secret shorter than 32 bytes throws here at startup.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationMs = accessExpirationMs;
    }

    public String generateAccessToken(String email) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(accessExpirationMs)))
                .signWith(key)
                .compact();
    }

    /** One-use-in-purpose, short-lived STOMP credential; never accepted as an HTTP access token. */
    public String generateChatSocketToken(String email) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("token_use", "chat_stomp")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(120)))
                .signWith(key)
                .compact();
    }

    public boolean isValidChatSocketToken(String token) {
        try {
            return "chat_stomp".equals(parse(token).get("token_use", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * The 10-minute GitHub connect token (R28, docs/integrations-docs.md §3.2): it carries the
     * repositories this user may connect to this project, each as
     * {@code installationId:repositoryId:owner/name}, so the GitHub user token is never stored.
     */
    public String generateGitHubConnectToken(String email, Long projectId, List<String> repositories) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("token_use", "github_connect")
                .claim("project_id", projectId)
                .claim("repositories", repositories)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(10))))
                .signWith(key)
                .compact();
    }

    /** The repositories of a valid, unexpired connect token issued to this user for this project. */
    public Optional<List<String>> readGitHubConnectToken(String token, String email, Long projectId) {
        try {
            Claims claims = parse(token);
            if (!"github_connect".equals(claims.get("token_use", String.class))
                    || !email.equals(claims.getSubject())
                    || !(claims.get("project_id") instanceof Number id) || id.longValue() != projectId
                    || !(claims.get("repositories") instanceof List<?> repositories)) {
                return Optional.empty();
            }
            return Optional.of(repositories.stream().map(String::valueOf).toList());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    // No refresh token here on purpose: refresh tokens are opaque rows, see RefreshTokenService.

    public String extractSubject(String token) {
        return parse(token).getSubject();
    }

    public boolean isValid(String token) {
        try {
            // Purpose tokens (chat STOMP, GitHub connect) never authenticate HTTP, even if copied to a cookie.
            return parse(token).get("token_use") == null;
        } catch (ExpiredJwtException e) {
            return false;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

}
