package team.sprintory_backend.notification.events;

import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.user.models.User;

/** Published inside the lifecycle transaction; never contains an archive reason. */
public record ProjectLifecycleChanged(Project project, User actor, ProjectLifecycleState from, ProjectLifecycleState to) {}
