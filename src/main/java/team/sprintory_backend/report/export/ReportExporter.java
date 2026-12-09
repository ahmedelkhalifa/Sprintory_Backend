package team.sprintory_backend.report.export;

import java.io.IOException;

public interface ReportExporter {
    ExportFile render(ExportDocument document) throws IOException;
    record ExportFile(byte[] bytes, String contentType, String filename) {}
}
