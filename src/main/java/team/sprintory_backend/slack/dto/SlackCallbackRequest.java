package team.sprintory_backend.slack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SlackCallbackRequest(@NotBlank @Size(max = 2048) String code,
    @NotBlank @Size(max = 128) String state) {
}
