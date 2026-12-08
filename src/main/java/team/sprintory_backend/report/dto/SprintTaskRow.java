package team.sprintory_backend.report.dto;

import team.sprintory_backend.project.models.BoardColumnCategory;

/** Sprint report (PMP-55): a live top-level task now in an active sprint; estimate null = unestimated. */
public record SprintTaskRow(Long taskId, Integer estimate, BoardColumnCategory category) {
}
