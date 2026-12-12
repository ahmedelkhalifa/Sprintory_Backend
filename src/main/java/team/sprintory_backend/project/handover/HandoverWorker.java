package team.sprintory_backend.project.handover;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team.sprintory_backend.attachment.storage.AttachmentStorage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** One worker per backend. The scheduler only dispatches, so mail and other jobs are not blocked. */
@Component
public class HandoverWorker {
    private static final Logger log = LoggerFactory.getLogger(HandoverWorker.class);
    private final HandoverJobRepository jobs;
    private final HandoverService service;
    private final HandoverArchiveBuilder archive;
    private final AttachmentStorage storage;
    @org.springframework.beans.factory.annotation.Value("${app.handover.worker-enabled:true}")
    private boolean enabled;
    private final AtomicBoolean busy = new AtomicBoolean();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r,"project-handover"); t.setDaemon(true); return t;
    });

    public HandoverWorker(HandoverJobRepository jobs,HandoverService service,HandoverArchiveBuilder archive,AttachmentStorage storage) {
        this.jobs=jobs;this.service=service;this.archive=archive;this.storage=storage;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    public void dispatch() {
        if(!enabled || !busy.compareAndSet(false,true)) return;
        try {
            worker.execute(() -> {
                try { runOne(); }
                catch(RuntimeException e) { log.warn("Handover worker failed: {}",e.getClass().getSimpleName()); }
                finally { busy.set(false); }
            });
        } catch(RuntimeException e) { busy.set(false); throw e; }
    }

    /** Also used by integration tests to exercise the exact worker path deterministically. */
    void runOne() {
        jobs.expireAbandoned();
        jobs.claim().ifPresent(this::generate);
    }

    @Scheduled(cron = "0 5 4 * * *")
    public void prune() { jobs.prune(); }

    private void generate(HandoverJob job) {
        Path temp=null;
        String key=null;
        boolean published=false;
        try {
            HandoverSnapshot snapshot=service.snapshot(job);
            temp=storage.createTempFile();
            archive.build(temp,snapshot);
            long size=Files.size(temp);
            key=storage.store(temp);
            published=service.finish(job,key,size);
            if(!published) service.fail(job,"Project completion changed. Request a new export.");
        } catch(Exception e) {
            // Never disclose a file path, storage key, S3 error or internal database message.
            log.warn("Handover job {} failed: {}",job.id(),e.getClass().getSimpleName());
            service.fail(job,"Handover export could not be generated. Try again.");
        } finally {
            storage.deleteTemp(temp);
            // Do not immediately delete an object after an ambiguous commit failure: the ready
            // transaction may have committed. Existing orphan cleanup will recover unused keys.
        }
    }

    @PreDestroy public void stop() { worker.shutdownNow(); }
}
