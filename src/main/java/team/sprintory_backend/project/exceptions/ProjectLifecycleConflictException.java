package team.sprintory_backend.project.exceptions;

/** A lifecycle transition or ordinary project mutation conflicts with the current state. */
public class ProjectLifecycleConflictException extends RuntimeException {
    public ProjectLifecycleConflictException(String message) { super(message); }
    public static ProjectLifecycleConflictException readOnly() {
        return new ProjectLifecycleConflictException("Project is read-only.");
    }
}
