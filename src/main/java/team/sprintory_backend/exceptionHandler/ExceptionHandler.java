package team.sprintory_backend.exceptionHandler;

import team.sprintory_backend.dependency.exceptions.DependencyConflict;
import jakarta.servlet.http.HttpServletRequest;
import team.sprintory_backend.timelog.exceptions.TimeEntryException;
import team.sprintory_backend.timelog.exceptions.TimeEntryConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import team.sprintory_backend.sprint.exceptions.SprintAlreadyActiveException;
import team.sprintory_backend.sprint.exceptions.SprintConflictException;
import team.sprintory_backend.task.exceptions.TaskDatesReadOnlyException;
import team.sprintory_backend.schedule.exceptions.ScheduleConflictConfirmationException;
import team.sprintory_backend.attachment.exceptions.FileTooLargeException;
import team.sprintory_backend.attachment.exceptions.FileTypeNotAllowedException;
import team.sprintory_backend.attachment.exceptions.TooManyFilesException;
import team.sprintory_backend.attachment.services.AttachmentService;
import team.sprintory_backend.calendar.exceptions.CalendarFeedException;
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.github.exceptions.GitHubIntegrationException;
import team.sprintory_backend.github.exceptions.InvalidWebhookSignatureException;
import team.sprintory_backend.mention.exceptions.InvalidMentionException;
import team.sprintory_backend.notification.email.EmailDeliveryException;
import team.sprintory_backend.project.exceptions.InvalidProjectRolesException;
import team.sprintory_backend.project.exceptions.LastProjectManagerException;
import team.sprintory_backend.project.exceptions.ProjectKeyTakenException;
import team.sprintory_backend.retro.exceptions.RetroConflictException;
import team.sprintory_backend.milestone.exceptions.MilestoneConflictException;
import team.sprintory_backend.allocation.exceptions.AllocationConflictException;
import team.sprintory_backend.security.exceptions.EmailAlreadyRegisteredException;
import team.sprintory_backend.security.exceptions.InvalidTokenException;
import team.sprintory_backend.security.exceptions.ProviderMismatchException;
import team.sprintory_backend.workspace.exceptions.LastWorkspaceAdminException;
import team.sprintory_backend.workspace.exceptions.WorkspaceArchivedException;
import team.sprintory_backend.workspace.exceptions.WorkspaceNotArchivedException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ExceptionHandler.class);

    @org.springframework.web.bind.annotation.ExceptionHandler(DependencyConflict.class)
    public ResponseEntity<ErrorResponse> handleDependencyConflict(DependencyConflict e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.builder()
            .timestamp(Instant.now()).status(409).code(e.code()).message(e.getMessage())
            .path(request.getRequestURI()).cyclePath(e.cyclePath()).openBlockers(e.openBlockers()).build());
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(ScheduleConflictConfirmationException.class)
    public ResponseEntity<ErrorResponse> handleScheduleConflict(ScheduleConflictConfirmationException e,
                                                                HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.builder()
            .timestamp(Instant.now()).status(409).code(ErrorCode.SCHEDULE_CONFLICT_CONFIRMATION_REQUIRED)
            .message(e.getMessage()).path(request.getRequestURI()).conflicts(e.conflicts()).build());
    }

    /**
     * Both cases return the same body on purpose, so the response never reveals
     * whether an email is registered.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler({
            BadCredentialsException.class, UsernameNotFoundException.class})
    public ResponseEntity<ErrorResponse> handleBadCredentials(HttpServletRequest request) {
        return body(HttpStatus.UNAUTHORIZED.value(), ErrorCode.AUTHENTICATION_ERROR,
                "Invalid email or password.", request);
    }

    /** A GitHub webhook delivery without a valid signature (docs/integrations-docs.md §4.1). */
    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidWebhookSignatureException.class)
    public ResponseEntity<ErrorResponse> handleInvalidWebhookSignature(InvalidWebhookSignatureException e,
                                                                       HttpServletRequest request) {
        return body(HttpStatus.UNAUTHORIZED.value(), ErrorCode.INVALID_WEBHOOK_SIGNATURE, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(team.sprintory_backend.slack.exceptions.SlackException.class)
    public ResponseEntity<ErrorResponse> handleSlack(team.sprintory_backend.slack.exceptions.SlackException e, HttpServletRequest request) {
        return body(e.status(), e.code(), e.getMessage(), request);
    }

    /** The assistant's 503, 409 and 429 refusals (docs/ai-docs.md §11.6). */
    @org.springframework.web.bind.annotation.ExceptionHandler(team.sprintory_backend.ai.agent.exceptions.AiException.class)
    public ResponseEntity<ErrorResponse> handleAi(team.sprintory_backend.ai.agent.exceptions.AiException e, HttpServletRequest request) {
        ResponseEntity<ErrorResponse> response = body(e.status(), e.code(), e.getMessage(), request);
        if (e.retryAfter() == 0) return response;
        return ResponseEntity.status(response.getStatusCode()).headers(response.getHeaders())
                .header("Retry-After", String.valueOf(e.retryAfter())).body(response.getBody());
    }

    /** Every GitHub 400, 409 and 502 carries its own status and code (docs/integrations-docs.md §3). */
    @org.springframework.web.bind.annotation.ExceptionHandler(GitHubIntegrationException.class)
    public ResponseEntity<ErrorResponse> handleGitHubIntegration(GitHubIntegrationException e,
                                                                 HttpServletRequest request) {
        return body(e.getStatus(), e.getCode(), e.getMessage(), request);
    }

    /** The calendar feeds' 409 and 429 (docs/integrations-docs.md §5). */
    @org.springframework.web.bind.annotation.ExceptionHandler(CalendarFeedException.class)
    public ResponseEntity<ErrorResponse> handleCalendarFeed(CalendarFeedException e, HttpServletRequest request) {
        return body(e.getStatus(), e.getCode(), e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> handleDisabled(HttpServletRequest request) {
        return body(HttpStatus.FORBIDDEN.value(), ErrorCode.ACCOUNT_NOT_ACTIVATED,
                "This account is not activated. Use the activation link we emailed you.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(HttpServletRequest request) {
        return body(HttpStatus.FORBIDDEN.value(), ErrorCode.ACCESS_DENIED,
                "You do not have access to this resource.", request);
    }

    /** Missing and not-visible resources get the same 404, see docs/api-conventions.md §5. */
    @org.springframework.web.bind.annotation.ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException e,
                                                        HttpServletRequest request) {
        return body(HttpStatus.NOT_FOUND.value(), ErrorCode.RESOURCE_NOT_FOUND,
                e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            SprintAlreadyActiveException.class)
    public ResponseEntity<ErrorResponse> handleSprintAlreadyActive(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.SPRINT_ALREADY_ACTIVE,
                "Another sprint is already active.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            team.sprintory_backend.sprint.exceptions.EarlyCloseConfirmationRequiredException.class)
    public ResponseEntity<ErrorResponse> handleEarlyClose(
            team.sprintory_backend.sprint.exceptions.EarlyCloseConfirmationRequiredException e,
            HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.EARLY_CLOSE_CONFIRMATION_REQUIRED,
                e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            SprintConflictException.class)
    public ResponseEntity<ErrorResponse> handleSprintConflict(
            SprintConflictException e,
            HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException.class)
    public ResponseEntity<ErrorResponse> handleProjectLifecycleConflict(
            team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException e, HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(TaskDatesReadOnlyException.class)
    public ResponseEntity<ErrorResponse> handleTaskDatesReadOnly(TaskDatesReadOnlyException e, HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT, e.getMessage(), request);
    }

    /** Every retro 409 carries its own code (docs/retrospectives-docs.md §5). */
    @org.springframework.web.bind.annotation.ExceptionHandler(RetroConflictException.class)
    public ResponseEntity<ErrorResponse> handleRetroConflict(RetroConflictException e, HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), e.getCode(), e.getMessage(), request);
    }

    /** Every milestone 409 carries its own code (docs/milestones-docs.md §3). */
    @org.springframework.web.bind.annotation.ExceptionHandler(MilestoneConflictException.class)
    public ResponseEntity<ErrorResponse> handleMilestoneConflict(MilestoneConflictException e,
                                                                 HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), e.getCode(), e.getMessage(), request);
    }

    /** Every allocation 409 carries its own code (docs/allocations-docs.md §3). */
    @org.springframework.web.bind.annotation.ExceptionHandler(AllocationConflictException.class)
    public ResponseEntity<ErrorResponse> handleAllocationConflict(AllocationConflictException e,
                                                                  HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), e.getCode(), e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(TimeEntryException.class)
    public ResponseEntity<ErrorResponse> handleTimeEntry(TimeEntryException e, HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), e.getCode(), e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(TimeEntryConflictException.class)
    public ResponseEntity<ErrorResponse> handleTimeEntryConflict(TimeEntryConflictException e, HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), e.getCode(), e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(team.sprintory_backend.chat.exceptions.ChatChannelConflictException.class)
    public ResponseEntity<ErrorResponse> handleChatChannelConflict(
            team.sprintory_backend.chat.exceptions.ChatChannelConflictException e, HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(BadRequestException e, HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.BAD_REQUEST, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            team.sprintory_backend.task.exceptions.OpenSubtasksConfirmationRequiredException.class)
    public ResponseEntity<ErrorResponse> handleOpenSubtasks(
            team.sprintory_backend.task.exceptions.OpenSubtasksConfirmationRequiredException e,
            HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.OPEN_SUBTASKS_CONFIRMATION_REQUIRED,
                e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            team.sprintory_backend.project.charter.exceptions.CharterReadOnlyException.class)
    public ResponseEntity<ErrorResponse> handleCharterReadOnly(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CHARTER_READ_ONLY,
                "The project charter is read-only in this project state.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(WorkspaceArchivedException.class)
    public ResponseEntity<ErrorResponse> handleWorkspaceArchived(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.WORKSPACE_ARCHIVED,
                "This workspace is archived. Restore it to make changes.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(WorkspaceNotArchivedException.class)
    public ResponseEntity<ErrorResponse> handleWorkspaceNotArchived(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.WORKSPACE_NOT_ARCHIVED,
                "Archive the workspace before deleting it.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(LastWorkspaceAdminException.class)
    public ResponseEntity<ErrorResponse> handleLastWorkspaceAdmin(LastWorkspaceAdminException e,
                                                                  HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.LAST_WORKSPACE_ADMIN, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(LastProjectManagerException.class)
    public ResponseEntity<ErrorResponse> handleLastProjectManager(LastProjectManagerException e,
                                                                  HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.LAST_PROJECT_MANAGER, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidProjectRolesException.class)
    public ResponseEntity<ErrorResponse> handleInvalidProjectRoles(InvalidProjectRolesException e,
                                                                   HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.INVALID_PROJECT_ROLES, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(ProjectKeyTakenException.class)
    public ResponseEntity<ErrorResponse> handleProjectKeyTaken(ProjectKeyTakenException e,
                                                               HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.PROJECT_KEY_TAKEN, e.getMessage(), request);
    }

    /** A comment, description or chat text that is not an allowed TipTap document (mentions-docs §2). */
    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidRichTextException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRichText(InvalidRichTextException e,
                                                               HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.INVALID_RICH_TEXT, e.getMessage(), request);
    }

    /** A newly added mention outside the project (mentions-docs §4). */
    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidMentionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidMention(InvalidMentionException e,
                                                              HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.INVALID_MENTION, e.getMessage(), request);
    }

    /**
     * A file over 20 MB (attachments-docs §3.1): refused by the service, or already by the
     * servlet's multipart limit before the controller runs. Both give the same answer.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler({
            FileTooLargeException.class, MaxUploadSizeExceededException.class})
    public ResponseEntity<ErrorResponse> handleFileTooLarge(HttpServletRequest request) {
        return body(HttpStatus.PAYLOAD_TOO_LARGE.value(), ErrorCode.FILE_TOO_LARGE,
                AttachmentService.FILE_TOO_LARGE, request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(TooManyFilesException.class)
    public ResponseEntity<ErrorResponse> handleTooManyFiles(TooManyFilesException e, HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.TOO_MANY_FILES, e.getMessage(), request);
    }

    /** Not on the allow-list, content not matching the extension, or macros (attachments-docs §3.1). */
    @org.springframework.web.bind.annotation.ExceptionHandler(FileTypeNotAllowedException.class)
    public ResponseEntity<ErrorResponse> handleFileTypeNotAllowed(FileTypeNotAllowedException e,
                                                                  HttpServletRequest request) {
        return body(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(), ErrorCode.FILE_TYPE_NOT_ALLOWED, e.getMessage(), request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidToken(HttpServletRequest request) {
        return body(HttpStatus.UNAUTHORIZED.value(), ErrorCode.INVALID_TOKEN,
                "This token is no longer valid. Please sign in again.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(ProviderMismatchException.class)
    public ResponseEntity<ErrorResponse> handleProviderMismatch(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.PROVIDER_MISMATCH,
                "This account uses Google sign-in. Continue with Google.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<ErrorResponse> handleEmailAlreadyRegistered(HttpServletRequest request) {
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT,
                "An account with this email already exists.", request);
    }

    /** SMTP details go to the log only; the client gets a generic retry message. */
    @org.springframework.web.bind.annotation.ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ErrorResponse> handleEmailDelivery(EmailDeliveryException e,
                                                             HttpServletRequest request) {
        log.error("Email delivery failed on {} {}", request.getMethod(), request.getRequestURI(), e);
        return body(HttpStatus.SERVICE_UNAVAILABLE.value(), ErrorCode.SERVICE_UNAVAILABLE,
                "We couldn't send the email. Please try again later.", request);
    }

    /**
     * Broken JSON or a value of the wrong type. This exception is not a Spring ErrorResponse,
     * so without this handler it would be reported as a 500.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.BAD_REQUEST,
                "Malformed request body.", request);
    }

    /**
     * A path or query value of the wrong type, e.g. {@code /workspaces/abc} for a numeric id.
     * Like the unreadable-body case, this is not a Spring ErrorResponse and would otherwise be a 500.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e,
                                                            HttpServletRequest request) {
        return body(HttpStatus.BAD_REQUEST.value(), ErrorCode.BAD_REQUEST,
                "Invalid value for '" + e.getName() + "'.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException e,
                                                        HttpServletRequest request) {
        log.warn("Constraint violation on {} {}", request.getMethod(), request.getRequestURI(), e);
        return body(HttpStatus.CONFLICT.value(), ErrorCode.CONFLICT,
                "That value is already in use.", request);
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e,
                                                          HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .code(ErrorCode.VALIDATION_ERROR)
                .message("Request validation failed.")
                .path(request.getRequestURI())
                .fieldErrors(fieldErrors)
                .build());
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(team.sprintory_backend.report.export.ExportException.class)
    public ResponseEntity<ErrorResponse> handleExport(team.sprintory_backend.report.export.ExportException e,
                                                       HttpServletRequest request) {
        ErrorCode code = switch (e.status()) {
            case 413 -> ErrorCode.EXPORT_TOO_LARGE;
            case 429 -> ErrorCode.EXPORT_RATE_LIMIT;
            case 503 -> ErrorCode.SERVICE_UNAVAILABLE;
            default -> ErrorCode.INTERNAL_ERROR;
        };
        return body(e.status(), code, e.getMessage(), request);
    }

    /**
     * The client went away: a tab closed with the bell's event stream open, or a fetch cancelled while the
     * answer was written. Nothing can reach it any more, so nothing is written and nothing is logged, as in
     * Spring's own ResponseEntityExceptionHandler; the catch-all below would log an ERROR and then fail to
     * write JSON into the event stream.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(AsyncRequestNotUsableException.class)
    public ResponseEntity<ErrorResponse> handleClientGone() {
        return null;
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e, HttpServletRequest request) {
        // Spring MVC's own exceptions (unknown path, wrong method, wrong content type) already
        // carry the correct status; without this branch they would all be reported as 500.
        if (e instanceof org.springframework.web.ErrorResponse spring) {
            int status = spring.getStatusCode().value();
            HttpStatus resolved = HttpStatus.resolve(status);
            ErrorCode code = (status == HttpStatus.NOT_FOUND.value())
                    ? ErrorCode.RESOURCE_NOT_FOUND
                    : (status == HttpStatus.NOT_IMPLEMENTED.value()
                        ? ErrorCode.NOT_IMPLEMENTED : ErrorCode.BAD_REQUEST);
            return body(status, code,
                    (resolved != null) ? resolved.getReasonPhrase() : "Request failed.", request);
        }

        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR.value(), ErrorCode.INTERNAL_ERROR,
                "Something went wrong. Please try again.", request);
    }

    private ResponseEntity<ErrorResponse> body(int status, ErrorCode code, String message,
                                               HttpServletRequest request) {
        return ResponseEntity.status(status).body(ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status)
                .code(code)
                .message(message)
                .path(request.getRequestURI())
                .build());
    }
}