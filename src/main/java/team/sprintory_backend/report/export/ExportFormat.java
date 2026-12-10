package team.sprintory_backend.report.export;

import team.sprintory_backend.exceptionHandler.BadRequestException;

public enum ExportFormat {
    PDF, CSV;
    public static ExportFormat parse(String value) {
        if ("pdf".equalsIgnoreCase(value)) return PDF;
        if ("csv".equalsIgnoreCase(value)) return CSV;
        throw new BadRequestException("Invalid format: use pdf or csv.");
    }
}
