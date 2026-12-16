package team.sprintory_backend.slack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SlackCancelRequest(@NotBlank @Size(max = 128) String state) {
}
