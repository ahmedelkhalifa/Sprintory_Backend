package team.sprintory_backend.ai.agent.proposals;

import org.springframework.security.access.AccessDeniedException;
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.mention.exceptions.InvalidMentionException;
import team.sprintory_backend.milestone.exceptions.MilestoneConflictException;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.task.exceptions.TaskDatesReadOnlyException;
import team.sprintory_backend.workspace.exceptions.WorkspaceArchivedException;

import java.util.List;

/**
 * A proposal's change was refused for the reason in the message, which the user reads on the card.
 *
 * <p>{@link #isRefusal} is the one list of service exceptions that mean "refused" (docs/ai-docs.md §15.8).
 * Anything else is a fault of ours: the proposal stays PENDING and the details go to the log only. Add an
 * exception here when an action calls a service that throws a new one with a user-safe message.
 */
public class ProposalRefusedException extends RuntimeException {

    private static final List<Class<? extends RuntimeException>> REFUSALS = List.of(
            ProposalRefusedException.class, BadRequestException.class, ResourceNotFoundException.class,
            AccessDeniedException.class, InvalidRichTextException.class, InvalidMentionException.class,
            ProjectLifecycleConflictException.class, WorkspaceArchivedException.class,
            TaskDatesReadOnlyException.class, SprintConflictException.class, MilestoneConflictException.class,
            team.sprintory_backend.sprint.exceptions.SprintAlreadyActiveException.class,
            team.sprintory_backend.allocation.exceptions.AllocationConflictException.class,
            team.sprintory_backend.timelog.exceptions.TimeEntryException.class,
            team.sprintory_backend.timelog.exceptions.TimeEntryConflictException.class,
            team.sprintory_backend.retro.exceptions.RetroConflictException.class,
            team.sprintory_backend.project.exceptions.LastProjectManagerException.class,
            team.sprintory_backend.project.exceptions.InvalidProjectRolesException.class,
            team.sprintory_backend.dependency.exceptions.DependencyConflict.class);

    public ProposalRefusedException(String message) {
        super(message);
    }

    public static boolean isRefusal(RuntimeException e) {
        if (ConfirmationType.requiredBy(e) != null) return false;
        return REFUSALS.stream().anyMatch(type -> type.isInstance(e));
    }
}
