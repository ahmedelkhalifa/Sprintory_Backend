package team.sprintory_backend.github.dto;

import jakarta.validation.constraints.NotBlank;

/** §3.2: the {@code code} GitHub put on the callback URL. Works once, for about 10 minutes. */
public record GitHubAuthorizeRequest(@NotBlank String code) {
}
