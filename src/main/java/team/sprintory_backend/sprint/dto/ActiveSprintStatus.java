package team.sprintory_backend.sprint.dto;

import team.sprintory_backend.sprint.models.BurndownStatus;

/** The active sprint with the label its Burndown page shows; null without committed points. */
public record ActiveSprintStatus(Long id, String name, BurndownStatus burndownStatus) {
}
