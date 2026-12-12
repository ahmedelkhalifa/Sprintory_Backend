package team.sprintory_backend.project.dto;

import jakarta.validation.constraints.Size;

public record ArchiveProjectRequest(@Size(max = 1000) String reason) {}
