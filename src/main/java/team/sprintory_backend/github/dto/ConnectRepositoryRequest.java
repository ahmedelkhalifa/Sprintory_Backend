package team.sprintory_backend.github.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** §3.3: one repository of the connect token from §3.2. */
public record ConnectRepositoryRequest(@NotBlank String connectToken, @NotNull Long repositoryId) {
}
