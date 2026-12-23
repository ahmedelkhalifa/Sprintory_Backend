package team.sprintory_backend.exceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.mention.exceptions.InvalidMentionException;
import team.sprintory_backend.project.exceptions.InvalidProjectRolesException;
import team.sprintory_backend.project.exceptions.LastProjectManagerException;
import team.sprintory_backend.workspace.exceptions.LastWorkspaceAdminException;

import static org.junit.jupiter.api.Assertions.*;

/** The error mappings added for workspaces, teams and projects; the body shape is api-conventions §4. */
class ExceptionHandlerTest {

    private ExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new ExceptionHandler();
        request = new MockHttpServletRequest("GET", "/api/v1/teams/42");
    }

    @Test
    void aClientThatWentAwayGetsNothingWritten() {
        assertNull(handler.handleClientGone());
    }

    @Test
    void notFoundAnswers404WithTheExceptionsMessage() {
        assertError(handler.handleNotFound(new ResourceNotFoundException("Team not found."), request),
                404, ErrorCode.RESOURCE_NOT_FOUND, "Team not found.");
    }

    @Test
    void badRequestAnswers400WithTheExceptionsMessage() {
        assertError(handler.handleBadRequest(
                        new BadRequestException("Some users are not members of this workspace."), request),
                400, ErrorCode.BAD_REQUEST, "Some users are not members of this workspace.");
    }

    @Test
    void archivedWorkspaceAnswers409() {
        assertError(handler.handleWorkspaceArchived(request),
                409, ErrorCode.WORKSPACE_ARCHIVED, "This workspace is archived. Restore it to make changes.");
    }

    @Test
    void deletingAnActiveWorkspaceAnswers409() {
        assertError(handler.handleWorkspaceNotArchived(request),
                409, ErrorCode.WORKSPACE_NOT_ARCHIVED, "Archive the workspace before deleting it.");
    }

    @Test
    void lastWorkspaceAdminAnswers409WithTheExceptionsMessage() {
        assertError(handler.handleLastWorkspaceAdmin(
                        new LastWorkspaceAdminException("A workspace must have at least one admin."), request),
                409, ErrorCode.LAST_WORKSPACE_ADMIN, "A workspace must have at least one admin.");
    }

    @Test
    void lastProjectManagerAnswers409WithTheExceptionsMessage() {
        assertError(handler.handleLastProjectManager(
                        new LastProjectManagerException("A project must have at least one Project Manager."), request),
                409, ErrorCode.LAST_PROJECT_MANAGER, "A project must have at least one Project Manager.");
    }

    @Test
    void invalidProjectRolesAnswers400WithTheExceptionsMessage() {
        assertError(handler.handleInvalidProjectRoles(
                        new InvalidProjectRolesException("Viewer cannot be combined with other roles."), request),
                400, ErrorCode.INVALID_PROJECT_ROLES, "Viewer cannot be combined with other roles.");
    }

    @Test
    void invalidRichTextAnswers400WithTheExceptionsMessage() {
        assertError(handler.handleInvalidRichText(
                        new InvalidRichTextException("Node type 'image' is not allowed."), request),
                400, ErrorCode.INVALID_RICH_TEXT, "Node type 'image' is not allowed.");
    }

    @Test
    void invalidMentionAnswers400WithTheExceptionsMessage() {
        assertError(handler.handleInvalidMention(
                        new InvalidMentionException("Only members of this project can be mentioned."), request),
                400, ErrorCode.INVALID_MENTION, "Only members of this project can be mentioned.");
    }

    @Test
    void aNonNumericPathVariableAnswers400InsteadOf500() throws NoSuchMethodException {
        MethodParameter teamId = new MethodParameter(
                ExceptionHandlerTest.class.getDeclaredMethod("endpoint", Long.class), 0);
        var mismatch = new MethodArgumentTypeMismatchException("abc", Long.class, "teamId", teamId, null);

        assertError(handler.handleTypeMismatch(mismatch, request),
                400, ErrorCode.BAD_REQUEST, "Invalid value for 'teamId'.");
    }

    @Test
    void attachmentRefusalsAnswer413_400And415() {
        assertError(handler.handleFileTooLarge(request),
                413, ErrorCode.FILE_TOO_LARGE, "File too large (max 20 MB).");
        assertError(handler.handleTooManyFiles(
                        new team.sprintory_backend.attachment.exceptions.TooManyFilesException(
                                "You can upload at most 5 files at once."), request),
                400, ErrorCode.TOO_MANY_FILES, "You can upload at most 5 files at once.");
        assertError(handler.handleFileTypeNotAllowed(
                        new team.sprintory_backend.attachment.exceptions.FileTypeNotAllowedException(
                                "setup.exe: this file type is not allowed."), request),
                415, ErrorCode.FILE_TYPE_NOT_ALLOWED, "setup.exe: this file type is not allowed.");
    }

    /** Stands in for a controller method with a numeric path variable. */
    @SuppressWarnings("unused")
    private static void endpoint(Long teamId) {
    }

    private static void assertError(ResponseEntity<ErrorResponse> response, int status, ErrorCode code,
                                    String message) {
        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(status, response.getStatusCode().value());
        assertEquals(status, body.getStatus());
        assertEquals(code, body.getCode());
        assertEquals(message, body.getMessage());
        assertEquals("/api/v1/teams/42", body.getPath());
        assertNotNull(body.getTimestamp());
        assertNull(body.getFieldErrors());
    }

    @Test
    void reportExportRefusalsDistinguishSizeRateAndTemporaryAvailability() {
        var size = team.sprintory_backend.report.export.ExportException.tooLarge();
        var rate = team.sprintory_backend.report.export.ExportException.tooMany();
        var timeout = team.sprintory_backend.report.export.ExportException.timedOut();
        var busy = team.sprintory_backend.report.export.ExportException.busy();
        assertError(handler.handleExport(size, request), 413, ErrorCode.EXPORT_TOO_LARGE, size.getMessage());
        assertError(handler.handleExport(rate, request), 429, ErrorCode.EXPORT_RATE_LIMIT, rate.getMessage());
        assertError(handler.handleExport(timeout, request), 503, ErrorCode.SERVICE_UNAVAILABLE, timeout.getMessage());
        assertError(handler.handleExport(busy, request), 503, ErrorCode.SERVICE_UNAVAILABLE, busy.getMessage());
    }
}