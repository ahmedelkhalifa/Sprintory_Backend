package team.sprintory_backend.allocation.exceptions;

import team.sprintory_backend.exceptionHandler.ErrorCode;

/**
 * Every 409 of the allocations (docs/allocations-docs.md §3). It carries its own code, so one
 * handler maps them all. Build it through the factories, which hold the documented messages.
 */
public class AllocationConflictException extends RuntimeException {

    private final ErrorCode code;

    private AllocationConflictException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }

    /**
     * The person already has an overlapping allocation of the same kind.
     *
     * @param target "this project", or the task key
     */
    public static AllocationConflictException overlap(String personName, int percent, String target,
                                                      String start, String end) {
        String period = end == null ? "from " + start + " until further notice" : "from " + start + " to " + end;
        return new AllocationConflictException(ErrorCode.ALLOCATION_OVERLAP,
                personName + " already has " + percent + "% on " + target + " " + period + ".");
    }

    /** The project is completed or archived. */
    public static AllocationConflictException readOnlyProject() {
        return new AllocationConflictException(ErrorCode.CONFLICT,
                "Allocations are read-only when the project is completed or archived.");
    }
}
