package team.sprintory_backend.project.handover;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.attachment.storage.AttachmentStorage;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.notification.models.NotificationChannel;
import team.sprintory_backend.notification.models.NotificationType;
import team.sprintory_backend.notification.services.*;
import team.sprintory_backend.project.dto.ProjectClosureSummary;
import team.sprintory_backend.project.exceptions.ProjectLifecycleConflictException;
import team.sprintory_backend.project.models.Project;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.repositories.ProjectRepository;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.project.services.ProjectClosureRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class HandoverService {
    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final ProjectClosureRepository summaries;
    private final HandoverJobRepository jobs;
    private final HandoverSnapshotLoader loader;
    private final AttachmentStorage storage;
    private final UserRepository users;
    private final NotificationService notifications;
    private final NotificationPreferenceService preferences;
    private final NotificationEmails emails;

    @Transactional
    public HandoverResponse request(User actor, Long projectId) {
        lock(projectId);
        Project project = manager(actor,projectId).project();
        var closure = currentClosure(project);
        var pending = jobs.pending(projectId);
        if(pending.isPresent()) {
            HandoverJob job = pending.get();
            if (actor.getId().equals(job.requestedBy())) return job.response(Instant.now());
            throw conflict("A handover export is already being generated. Try again shortly.");
        }
        return jobs.reusable(projectId,closure.id(),actor.getId()).orElseGet(() -> jobs.create(projectId,closure.id(),actor.getId()))
                .response(Instant.now());
    }

    @Transactional(readOnly = true)
    public List<HandoverResponse> list(User actor,Long projectId) {
        currentClosure(manager(actor,projectId).project());
        Instant now = Instant.now();
        return jobs.recent(projectId).stream().map(j -> j.response(now)).toList();
    }
    @Transactional(readOnly = true)
    public HandoverResponse get(User actor,Long projectId,UUID jobId) {
        currentClosure(manager(actor,projectId).project());
        return job(projectId,jobId).response(Instant.now());
    }

    public record Download(String fileName,long size,Resource resource) {}
    @Transactional(readOnly = true,isolation = Isolation.REPEATABLE_READ)
    public Download download(User actor,Long projectId,UUID jobId) {
        Project project = manager(actor,projectId).project();
        HandoverJob job = job(projectId,jobId);
        if (project.getLifecycleStatus() != ProjectLifecycleState.COMPLETED
                || !"READY".equals(job.status()) || job.expired(Instant.now())
                || !currentClosure(project).id().equals(job.closureId())) throw missing();
        return new Download(project.getKey()+"_handover_"+job.id()+".zip",job.sizeBytes(),storage.load(job.storageKey()));
    }

    @Transactional(readOnly = true,isolation = Isolation.REPEATABLE_READ,timeout = 30)
    public HandoverSnapshot snapshot(HandoverJob job) {
        var project = manager(requester(job),job.projectId()).project();
        var closure = currentClosure(project);
        if (!closure.id().equals(job.closureId())) throw conflict("Project completion has changed.");
        return loader.load(closure);
    }

    /** Called after bytes have been safely stored. Recheck authorization and completion under lock. */
    @Transactional
    public boolean finish(HandoverJob job,String key,long size) {
        lock(job.projectId());
        User actor = requester(job);
        Project project = manager(actor,job.projectId()).project();
        if (!currentClosure(project).id().equals(job.closureId())) return false;
        if(jobs.ready(job.id(),key,size) == 0) return false;
        notify(actor,project,NotificationType.PROJECT_HANDOVER_READY,"Handover export is ready. Download it within 7 days.");
        return true;
    }

    @Transactional
    public void fail(HandoverJob job,String message) {
        // If a reopen or workspace deletion already invalidated the job, leave it alone.
        if(jobs.fail(job.id(),message) == 0) return;
        try {
            User actor = requester(job);
            Project project = manager(actor,job.projectId()).project();
            notify(actor,project,NotificationType.PROJECT_HANDOVER_FAILED,"Handover export failed. Request a new export.");
        } catch (ResourceNotFoundException | AccessDeniedException ignored) {
            // No notification to someone who lost permission or whose account was deleted.
        }
    }

    private void notify(User actor,Project project,NotificationType type,String message) {
        var subject = NotificationSubject.project(project,null);
        notifications.create(actor.getId(),type,subject,message,null);
        if(preferences.isEnabled(actor.getId(),type.category(),NotificationChannel.EMAIL))
            emails.queue(actor.getId(),type,subject,message,null);
    }
    private User requester(HandoverJob job) {
        if(job.requestedBy()==null) throw missing();
        return users.findById(job.requestedBy()).filter(User::isEnabled).orElseThrow(HandoverService::missing);
    }
    private ProjectAccessResult manager(User actor,Long projectId) {
        var checked = access.require(projectId,actor,ProjectPermission.ARCHIVE_PROJECT);
        // A nonmember workspace admin may manage the lifecycle, but not export project work.
        if(checked.projectMember()==null || !checked.can(ProjectPermission.VIEW_WORK)) throw missing();
        return checked;
    }
    private ProjectClosureSummary.Saved currentClosure(Project project) {
        if(project.getLifecycleStatus()!=ProjectLifecycleState.COMPLETED) throw conflict("Only completed projects can be handed over.");
        return summaries.latest(project.getId()).orElseThrow(() -> conflict("This project has no closure summary."));
    }
    private HandoverJob job(Long projectId,UUID id) { return jobs.find(projectId,id).orElseThrow(HandoverService::missing); }
    private void lock(Long id) { projects.lockLifecycleState(id).orElseThrow(HandoverService::missing); }
    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("Handover export not found."); }
    private static ProjectLifecycleConflictException conflict(String message) { return new ProjectLifecycleConflictException(message); }
}
