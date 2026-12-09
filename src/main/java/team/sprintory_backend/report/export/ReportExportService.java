package team.sprintory_backend.report.export;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionTimedOutException;
import team.sprintory_backend.user.models.User;

import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

@Service
public class ReportExportService {
    private final ReportExportData data;
    private final CsvReportExporter csv;
    private final PdfReportExporter pdf;
    private final ExportRateLimiter limiter;
    private final ApplicationEventPublisher events;
    private final long timeoutMillis;

    @Autowired
    public ReportExportService(ReportExportData data, CsvReportExporter csv, PdfReportExporter pdf,
                               ExportRateLimiter limiter, ApplicationEventPublisher events) {
        this(data, csv, pdf, limiter, events, 15_000);
    }

    // Smaller deadline for deterministic cancellation tests, not externally configurable.
    ReportExportService(ReportExportData data, CsvReportExporter csv, PdfReportExporter pdf,
                        ExportRateLimiter limiter, ApplicationEventPublisher events, long timeoutMillis) {
        this.data = data; this.csv = csv; this.pdf = pdf; this.limiter = limiter; this.events = events;
        this.timeoutMillis = timeoutMillis;
    }

    // No unbounded queue; PDF layout/encoding is CPU and memory intensive. Timed-out work is
    // interrupted; if a library ignores interruption, its worker remains occupied until it exits.
    private final ExecutorService workers = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new SynchronousQueue<>(), r -> { Thread t = new Thread(r, "report-export"); t.setDaemon(true); return t; });
    @PreDestroy void stop() { workers.shutdownNow(); }

    public ReportExporter.ExportFile project(User actor, Long projectId, String report, String rawFormat, Map<String,String> params) {
        ExportFormat format = ExportFormat.parse(rawFormat);
        return export(actor, format, () -> data.project(actor, projectId, report, format, params));
    }
    public ReportExporter.ExportFile sprint(User actor, Long sprintId, String rawFormat, Map<String,String> params) {
        ExportFormat format = ExportFormat.parse(rawFormat);
        return export(actor, format, () -> data.sprint(actor, sprintId, params));
    }
    private record Generated(ReportExporter.ExportFile file, ReportExported event) {}
    private ReportExporter.ExportFile export(User actor, ExportFormat format, Supplier<ExportDocument> loader) {
        limiter.acquire(actor.getId());
        Future<Generated> future;
        try {
            future = workers.submit(() -> {
                var doc = loader.get();
                var file = (format == ExportFormat.PDF ? pdf : csv).render(doc);
                return new Generated(file, new ReportExported(actor, doc.projectId(), doc.report(), format, doc.filters()));
            });
        } catch (RejectedExecutionException e) { throw ExportException.tooMany(); }
        Generated generated;
        try { generated = future.get(timeoutMillis, TimeUnit.MILLISECONDS); }
        catch (TimeoutException e) { future.cancel(true); throw ExportException.tooLarge(); }
        catch (InterruptedException e) { future.cancel(true); Thread.currentThread().interrupt(); throw ExportException.tooLarge(); }
        catch (ExecutionException e) {
            Throwable cause = e.getCause();
            for (Throwable error = cause; error != null; error = error.getCause()) {
                if (error instanceof ExportException refusal) throw refusal;
                if (error instanceof QueryTimeoutException || error instanceof TransactionTimedOutException) throw ExportException.tooLarge();
            }
            if (cause instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("Report generation failed.", cause);
        }
        // The worker never writes an audit entry after its HTTP request times out.
        events.publishEvent(generated.event());
        return generated.file();
    }
}
