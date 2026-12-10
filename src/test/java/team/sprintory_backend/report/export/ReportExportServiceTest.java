package team.sprintory_backend.report.export;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.TransactionTimedOutException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.user.models.User;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportExportServiceTest {
    private final ReportExportData data = mock(ReportExportData.class);
    private final CsvReportExporter csv = mock(CsvReportExporter.class);
    private final PdfReportExporter pdf = mock(PdfReportExporter.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final User actor = User.builder().id(1L).firstName("Test").lastName("User").build();
    private final ExportDocument document = new ExportDocument(10,"PMP","Project","progress","Progress",ZonedDateTime.now(),"Test User",Map.of("From","2026-12-01"),List.of(),List.of());
    private ReportExportService service;

    private void setup(long deadline) {
        service = new ReportExportService(data,csv,pdf,new ExportRateLimiter(),events,deadline);
        when(data.project(actor,10L,"progress",ExportFormat.CSV,Map.of())).thenReturn(document);
    }
    @AfterEach void cleanup() { if (service != null) service.stop(); }
    @Test void successfulGenerationPublishesEffectiveFilters() throws Exception {
        setup(5000);
        var file = new ReportExporter.ExportFile(new byte[]{1,2},"application/zip","PMP.zip");
        when(csv.render(document)).thenReturn(file);
        assertSame(file,service.project(actor,10L,"progress","csv",Map.of()));
        verify(events).publishEvent(new ReportExported(actor,10L,"progress",ExportFormat.CSV,document.filters()));
    }
    @Test void deniedOrFailedExportsNeverPublishAnEvent() throws Exception {
        setup(5000);
        when(csv.render(document)).thenThrow(ExportException.tooLarge());
        assertEquals(413,assertThrows(ExportException.class,() -> service.project(actor,10L,"progress","csv",Map.of())).status());
        when(data.project(actor,10L,"progress",ExportFormat.CSV,Map.of())).thenThrow(new ResourceNotFoundException("Project not found."));
        assertThrows(ResourceNotFoundException.class,() -> service.project(actor,10L,"progress","csv",Map.of()));
        verifyNoInteractions(events);
    }
    @Test void timedOutGenerationIsInterruptedAndCannotPublishLater() throws Exception {
        setup(500);
        var interrupted = new CountDownLatch(1);
        when(csv.render(document)).thenAnswer(invocation -> {
            try { new CountDownLatch(1).await(); }
            catch (InterruptedException e) { interrupted.countDown(); Thread.currentThread().interrupt(); }
            return new ReportExporter.ExportFile(new byte[]{1},"application/zip","late.zip");
        });
        var refusal = assertThrows(ExportException.class,() -> service.project(actor,10L,"progress","csv",Map.of()));
        assertEquals(503, refusal.status());
        assertEquals("The export took too long. Try again, or narrow the date range or filters.", refusal.getMessage());
        assertTrue(interrupted.await(2,TimeUnit.SECONDS));
        verifyNoInteractions(events);
    }
    @Test void databaseTimeoutsAreServiceUnavailableAndNeverAudited() {
        setup(5000);
        for (RuntimeException timeout : List.of(new QueryTimeoutException("slow query"),
                new TransactionTimedOutException("slow transaction"))) {
            doThrow(timeout).when(data).project(actor,10L,"progress",ExportFormat.CSV,Map.of());
            var refusal = assertThrows(ExportException.class, () -> service.project(actor,10L,"progress","csv",Map.of()));
            assertEquals(503, refusal.status());
            assertEquals(ExportException.timedOut().getMessage(), refusal.getMessage());
        }
        verifyNoInteractions(events);
    }

    @Test void bothWorkersBusyReturns503Not429() throws Exception {
        setup(10_000);
        var entered = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        var file = new ReportExporter.ExportFile(new byte[]{1},"application/zip","PMP.zip");
        when(csv.render(document)).thenAnswer(invocation -> {
            entered.countDown();
            if (!release.await(8, TimeUnit.SECONDS)) throw new IllegalStateException("Test release deadline");
            return file;
        });
        var callers = Executors.newFixedThreadPool(2);
        try {
            var first = callers.submit(() -> service.project(actor,10L,"progress","csv",Map.of()));
            var second = callers.submit(() -> service.project(actor,10L,"progress","csv",Map.of()));
            assertTrue(entered.await(3, TimeUnit.SECONDS), "Both export workers must be occupied");
            var refusal = assertThrows(ExportException.class, () -> service.project(actor,10L,"progress","csv",Map.of()));
            assertEquals(503, refusal.status());
            assertEquals("The export service is busy. Please try again shortly.", refusal.getMessage());
            verifyNoInteractions(events);
            release.countDown();
            assertSame(file, first.get(5, TimeUnit.SECONDS));
            assertSame(file, second.get(5, TimeUnit.SECONDS));
            verify(events, times(2)).publishEvent(new ReportExported(actor,10L,"progress",ExportFormat.CSV,document.filters()));
        } finally {
            release.countDown();
            callers.shutdownNow();
        }
    }
}
