package team.sprintory_backend.github.dto;

import jakarta.validation.constraints.NotNull;

/** §3.5. A wrapper type, so a missing value gives a validation error instead of "Malformed request body". */
public record AutoMoveRequest(@NotNull Boolean autoMove) {
}
