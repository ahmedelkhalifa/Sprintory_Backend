package team.sprintory_backend.ai.agent.exceptions;

import team.sprintory_backend.exceptionHandler.ErrorCode;

/** The assistant's own refusals (docs/ai-docs.md §11.6). Fixed messages; never provider text. */
public final class AiException extends RuntimeException {
    private final int status;
    private final ErrorCode code;

    private AiException(int status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public ErrorCode code() {
        return code;
    }

    public static AiException unavailable() {
        return new AiException(503, ErrorCode.AI_UNAVAILABLE, "The assistant is not available right now.");
    }

    public static AiException disabled() {
        return new AiException(409, ErrorCode.AI_DISABLED, "The assistant is turned off for this workspace.");
    }

    public static AiException rateLimited() {
        return new AiException(429, ErrorCode.AI_RATE_LIMIT, "You have sent too many questions. Try again later.");
    }

    public static AiException budgetExceeded() {
        return new AiException(429, ErrorCode.AI_BUDGET_EXCEEDED, "This month's assistant budget is used up.");
    }
}
