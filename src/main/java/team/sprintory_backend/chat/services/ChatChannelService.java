package team.sprintory_backend.chat.services;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.chat.dto.ChatChannelResponse;
import team.sprintory_backend.chat.events.ChatChannelChanged;
import team.sprintory_backend.chat.exceptions.ChatChannelConflictException;
import team.sprintory_backend.chat.models.ProjectChatChannel;
import team.sprintory_backend.chat.repositories.ChatReadRepository;
import team.sprintory_backend.chat.repositories.ProjectChatChannelRepository;
import team.sprintory_backend.chat.repositories.ProjectChatMessageRepository;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.workspace.services.WorkspaceAccess;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatChannelService {
    private final ProjectAccess access;
    private final WorkspaceAccess workspaceAccess;
    private final ProjectChatChannelRepository channels;
    private final ProjectChatMessageRepository messages;
    private final ChatReadRepository reads;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public ChatChannelResponse.Channels list(User caller, Long projectId) {
        return response(requireMember(caller, projectId, ProjectPermission.VIEW_WORK), caller);
    }

    @Transactional
    public ChatChannelResponse create(User caller, Long projectId, String name) {
        var result = manager(caller, projectId);
        String clean = validateName(name);
        ensureAvailable(projectId, clean, 0);
        ProjectChatChannel channel = new ProjectChatChannel();
        channel.setProjectId(projectId);
        channel.setName(clean);
        channel.setCreatedAt(Instant.now());
        channels.saveAndFlush(channel);
        changed(channel);
        return single(result, caller, channel.getId());
    }

    @Transactional
    public ChatChannelResponse rename(User caller, Long projectId, Long channelId, String name) {
        var result = manager(caller, projectId);
        var channel = resolve(projectId, channelId);
        if (channel.isDefaultChannel()) throw new ChatChannelConflictException("General cannot be renamed.");
        requireActive(channel);
        String clean = validateName(name);
        ensureAvailable(projectId, clean, channelId);
        if (!channel.getName().equals(clean)) {
            channel.setName(clean);
            channels.flush();
            changed(channel);
        }
        return single(result, caller, channelId);
    }

    @Transactional
    public ChatChannelResponse archive(User caller, Long projectId, Long channelId, boolean archive) {
        var result = manager(caller, projectId);
        var channel = resolve(projectId, channelId);
        if (archive && channel.isDefaultChannel()) {
            throw new ChatChannelConflictException("General cannot be archived.");
        }
        if (archive != (channel.getArchivedAt() != null)) {
            channel.setArchivedAt(archive ? Instant.now() : null);
            channels.flush();
            changed(channel);
        }
        return single(result, caller, channelId);
    }

    @Transactional
    public ChatChannelResponse.ReadResponse markRead(User caller, Long projectId, Long channelId, Long through) {
        var result = requireMember(caller, projectId, ProjectPermission.VIEW_WORK);
        resolve(projectId, channelId);
        if (through == null || through < 1) throw new BadRequestException("throughMessageId must be positive.");
        if (!reads.lockMembership(projectId, caller.getId())) throw new ResourceNotFoundException("Project not found.");
        if (messages.findByIdAndProjectIdAndChannelId(through, projectId, channelId).isEmpty()) {
            throw new ResourceNotFoundException("Chat message not found.");
        }
        reads.advance(projectId, channelId, caller.getId(), through);
        var response = response(result, caller);
        var row = response.channels().stream().filter(c -> c.id().equals(channelId)).findFirst().orElseThrow();
        return new ChatChannelResponse.ReadResponse(channelId, row.lastReadMessageId(),
                row.unreadCount(), response.unreadCount());
    }

    @Transactional(readOnly = true)
    public ChatChannelResponse.WorkspaceUnread workspaceUnread(User caller, Long workspaceId) {
        workspaceAccess.requireMember(workspaceId, caller);
        return new ChatChannelResponse.WorkspaceUnread(reads.workspaceUnread(workspaceId, caller.getId()));
    }

    /** Resolve legacy calls only to General. Must be used after project authorization. */
    public ProjectChatChannel resolve(Long projectId, Long channelId) {
        return (channelId == null ? channels.findByProjectIdAndDefaultChannelTrue(projectId)
                : channels.findByIdAndProjectId(channelId, projectId))
                .orElseThrow(() -> new ResourceNotFoundException("Chat channel not found."));
    }

    public static void requireActive(ProjectChatChannel channel) {
        if (channel.getArchivedAt() != null) {
            throw new ChatChannelConflictException("This chat channel is archived.");
        }
    }

    private ProjectAccessResult requireMember(User caller, Long projectId, ProjectPermission permission) {
        var result = access.require(projectId, caller, permission);
        if (result.projectMember() == null) throw new AccessDeniedException("Project membership required.");
        return result;
    }

    private ProjectAccessResult manager(User caller, Long projectId) {
        var result = requireMember(caller, projectId, ProjectPermission.EDIT_SETTINGS);
        access.requireWritable(result);
        return result;
    }

    private static String validateName(String name) {
        if (name == null || name.codePoints().anyMatch(cp -> Character.isISOControl(cp)
                || cp == 0x2028 || cp == 0x2029)) {
            throw new BadRequestException("Channel name must be non-empty and single-line.");
        }
        String clean = name.replaceAll("^[\\p{Z}\\s]+|[\\p{Z}\\s]+$", "");
        if (clean.isBlank()) throw new BadRequestException("Channel name must be non-empty.");
        if (clean.codePointCount(0, clean.length()) > 60) {
            throw new BadRequestException("Channel name must have at most 60 characters.");
        }
        return clean;
    }

    private void ensureAvailable(Long projectId, String name, long excludedId) {
        // The project lifecycle row is locked by manager(), serializing competing channel writers.
        if (channels.nameTaken(projectId, name, excludedId)) {
            throw new ChatChannelConflictException("A channel with this name already exists.");
        }
    }

    private void changed(ProjectChatChannel channel) {
        events.publishEvent(new ChatChannelChanged(channel.getProjectId(), channel.getId()));
    }

    private ChatChannelResponse.Channels response(ProjectAccessResult result, User caller) {
        boolean writable = result.project().getLifecycleStatus() == ProjectLifecycleState.ACTIVE
                && !result.workspaceMember().getWorkspace().isArchived();
        List<ChatChannelResponse> rows = reads.channels(result.project().getId(), caller.getId(),
                writable && result.can(ProjectPermission.COMMENT));
        Long defaultId = rows.stream().filter(ChatChannelResponse::defaultChannel)
                .map(ChatChannelResponse::id).findFirst().orElseThrow();
        return new ChatChannelResponse.Channels(defaultId, writable && result.can(ProjectPermission.EDIT_SETTINGS),
                rows.stream().mapToLong(ChatChannelResponse::unreadCount).sum(), rows);
    }

    private ChatChannelResponse single(ProjectAccessResult result, User caller, Long channelId) {
        return response(result, caller).channels().stream().filter(c -> c.id().equals(channelId))
                .findFirst().orElseThrow();
    }
}
