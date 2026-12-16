package team.sprintory_backend.project.handover;

import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.common.CsvCells;
import team.sprintory_backend.project.dto.ProjectClosureSummary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** File-backed ZIP. Attachment bytes are streamed, never loaded as one byte array. */
@Component
@RequiredArgsConstructor
class HandoverArchiveBuilder {
    static final long MAX_ZIP_BYTES = 600L * 1024 * 1024;
    private static final long BUILD_NANOS = Duration.ofMinutes(10).toNanos();
    static final List<String> TASK_COLUMNS = List.of("id","key","title","type","priority","statusId","statusName","statusCategory",
            "closedAsWontDo","assigneeId","assigneeName","assigneeIds","assignees","estimate","estimateMinutes","description","parentTaskId","sprintId",
            "milestoneId","startDate","dueDate","createdAt","updatedAt","carriedOverCount","labels");
    private final AttachmentStorage storage;
    private final ObjectMapper json;

    void build(Path file, HandoverSnapshot snapshot) throws IOException {
        long deadline = System.nanoTime() + BUILD_NANOS;
        try (var zip = new ZipOutputStream(new LimitedOutput(Files.newOutputStream(file)), StandardCharsets.UTF_8)) {
            write(zip,"closure-summary.html",html(snapshot.closure().summary()));
            write(zip,"closure-summary.json",json.writeValueAsString(snapshot.closure()));
            write(zip,"tasks.json",json.writeValueAsString(snapshot.tasks()));
            csv(zip,snapshot.tasks());
            write(zip,"comments.json",json.writeValueAsString(snapshot.comments()));
            write(zip,"history.json",json.writeValueAsString(snapshot.history()));
            var manifest = snapshot.attachments().stream().map(a -> Map.of("id",a.id(),"taskId",a.taskId(),"taskKey",a.taskKey(),
                    "fileName",a.fileName(),"type",a.type(),"sizeBytes",a.sizeBytes(),"path",a.zipPath())).toList();
            write(zip,"attachments.json",json.writeValueAsString(manifest));
            byte[] buffer = new byte[64 * 1024];
            for (var attachment : snapshot.attachments()) {
                checkDeadline(deadline);
                zip.putNextEntry(new ZipEntry(attachment.zipPath()));
                long remaining = attachment.sizeBytes();
                try (InputStream input = storage.load(attachment.storageKey()).getInputStream()) {
                    while (remaining > 0) {
                        checkDeadline(deadline);
                        int n = input.read(buffer,0,(int)Math.min(buffer.length,remaining));
                        if (n < 0) throw new IOException("Attachment size mismatch");
                        if (n == 0) continue;
                        zip.write(buffer,0,n);
                        remaining -= n;
                    }
                    if (input.read() != -1) throw new IOException("Attachment size mismatch");
                }
                zip.closeEntry();
            }
            checkDeadline(deadline);
        }
    }

    private static void checkDeadline(long deadline) throws IOException {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0)
            throw new IOException("Handover generation interrupted or timed out");
    }

    private static void write(ZipOutputStream zip,String name,String value) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void csv(ZipOutputStream zip,List<JsonNode> tasks) throws IOException {
        zip.putNextEntry(new ZipEntry("tasks.csv"));
        var writer = new OutputStreamWriter(zip,StandardCharsets.UTF_8);
        writer.write('﻿');
        var printer = new CSVPrinter(writer,CSVFormat.DEFAULT);
        printer.printRecord(TASK_COLUMNS);
        for (JsonNode task : tasks) {
            List<String> row = new ArrayList<>();
            for (String column : TASK_COLUMNS) {
                JsonNode value = task.get(column);
                row.add(value == null || value.isNull() ? "" : value.isNumber() || value.isBoolean() ? value.toString()
                        : CsvCells.safe(value.isTextual() ? value.asText() : value.toString()));
            }
            printer.printRecord(row);
        }
        printer.flush();
        zip.closeEntry();
    }

    static String html(ProjectClosureSummary summary) {
        var out = new StringBuilder("""
                <!doctype html><html lang="en"><head><meta charset="utf-8"><title>Project closure summary</title>
                <style>body{font:15px Arial,sans-serif;color:#172B4D;max-width:1000px;margin:40px auto;padding:0 24px}
                h1{font-size:28px}h2{font-size:19px;margin-top:30px}table{width:100%;border-collapse:collapse}
                th,td{border-bottom:1px solid #DFE1E6;text-align:left;padding:8px;vertical-align:top;overflow-wrap:anywhere}
                th{color:#626F86}p{line-height:1.55}.lessons{white-space:pre-wrap;overflow-wrap:anywhere}@media print{body{margin:0;padding:0}tr{break-inside:avoid}}</style>
                </head><body><p>Sprintory · Project closure</p><h1>""");
        out.append(escape(summary.projectName())).append(" (").append(escape(summary.projectKey())).append(")</h1>");
        out.append("<p>").append(escape(summary.startDate())).append(" – ").append(escape(summary.endDate()))
                .append("<br>Completed by ").append(escape(summary.completedBy())).append("</p>");
        out.append("<h2>Delivery</h2><p>").append(summary.deliveredTasks()).append(" delivered / ")
                .append(summary.notDeliveredTasks()).append(" not delivered tasks<br>")
                .append(summary.deliveredSubtasks()).append(" delivered / ").append(summary.notDeliveredSubtasks()).append(" not delivered subtasks</p>");
        out.append("<h2>Lessons learned</h2><p class=\"lessons\">").append(escape(summary.lessonsLearned())).append("</p>");
        out.append("<h2>Members</h2><table><thead><tr><th>Name</th><th>Roles</th></tr></thead><tbody>");
        for(var member: summary.members()) row(out,member.name(),member.roles());
        out.append("</tbody></table><h2>Sprints and velocity</h2><p>Average velocity: ")
                .append(escape(summary.averageVelocity())).append(" (last ").append(summary.averageOf()).append(" completed sprints)</p>")
                .append("<table><thead><tr><th>Sprint</th><th>Status</th><th>Start</th><th>End</th><th>Committed points</th><th>Completed points</th></tr></thead><tbody>");
        for(var sprint: summary.sprints()) row(out,sprint.name(),sprint.status(),sprint.startDate(),sprint.endDate(),sprint.committedPoints(),sprint.completedPoints());
        out.append("</tbody></table><h2>Task outcomes</h2><table><thead><tr><th>Key</th><th>Title</th><th>Workflow column</th><th>Outcome</th></tr></thead><tbody>");
        for(var task: summary.tasks()) row(out,task.key(),task.title(),task.status(),task.delivered()?"Delivered":task.closedAsWontDo()?"Won't do (not delivered)":"Not delivered");
        return out.append("</tbody></table></body></html>").toString();
    }
    private static void row(StringBuilder out,Object... values) {
        out.append("<tr>");
        for(Object value:values) out.append("<td>").append(escape(value)).append("</td>");
        out.append("</tr>");
    }
    private static String escape(Object value) { return HtmlUtils.htmlEscape(value == null ? "—" : value.toString()); }

    private static final class LimitedOutput extends FilterOutputStream {
        private long written;
        LimitedOutput(OutputStream out) { super(out); }
        private void check(int n) throws IOException {
            if (n > MAX_ZIP_BYTES-written) throw new IOException("Handover ZIP exceeds limit");
            written += n;
        }
        @Override public void write(int b) throws IOException { check(1);out.write(b); }
        @Override public void write(byte[] b,int off,int len) throws IOException { check(len);out.write(b,off,len); }
    }
}
