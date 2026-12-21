package team.sprintory_backend.chat.services;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.sprintory_backend.audit.models.AuditTarget;
import team.sprintory_backend.chat.dto.ChatHistoryResponse;
import team.sprintory_backend.chat.dto.ChatMessageResponse;
import team.sprintory_backend.chat.events.ChatChanged;
import team.sprintory_backend.notification.events.ProjectChatMentioned;
import team.sprintory_backend.chat.models.ProjectChatMessage;
import team.sprintory_backend.chat.models.ProjectChatChannel;
import team.sprintory_backend.chat.repositories.ProjectChatMessageRepository;
import team.sprintory_backend.common.richtext.InvalidRichTextException;
import team.sprintory_backend.common.richtext.RichTextDocument;
import team.sprintory_backend.common.richtext.RichTextMention;
import team.sprintory_backend.common.richtext.RichTextParser;
import team.sprintory_backend.exceptionHandler.BadRequestException;
import team.sprintory_backend.exceptionHandler.ResourceNotFoundException;
import team.sprintory_backend.mention.services.MentionService;
import team.sprintory_backend.project.models.ProjectPermission;
import team.sprintory_backend.project.services.ProjectAccess;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.team.models.Team;
import team.sprintory_backend.team.repositories.TeamRepository;
import team.sprintory_backend.user.models.User;
import team.sprintory_backend.user.repositories.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Channel-scoped project chat, sharing the same rich-text and mentions rules as task comments. */
@Service
@RequiredArgsConstructor
public class ChatService {
    public static final int MAX_LENGTH = 10_000;

    private final ProjectAccess access;
    private final ProjectChatMessageRepository repository;
    private final RichTextParser richText;
    private final MentionService mentions;
    private final ObjectMapper mapper;
    private final UserRepository users;
    private final TeamRepository teams;
    private final ApplicationEventPublisher events;
    private final ChatChannelService channels;

    @Transactional(readOnly = true)
    public ChatHistoryResponse history(User caller, Long projectId, Long before, int limit) {
        return history(caller, projectId, null, before, null, limit);
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse history(User caller, Long projectId, Long channelId, Long before, Long at, int limit) {
        requireMember(caller, projectId);
        var channel = channels.resolve(projectId, channelId);
        if (at != null && (at < 1 || before != null)) throw new BadRequestException("Use one positive history cursor.");
        if (at != null) requireMessage(projectId, channel.getId(), at);
        if (limit < 1 || limit > 100 || (before != null && before < 1)) {
            throw new BadRequestException("limit must be 1..100 and before must be positive.");
        }
        var page = PageRequest.of(0, limit + 1);
        List<ProjectChatMessage> newest = at != null
                ? repository.findByChannelIdAndIdLessThanEqualOrderByIdDesc(channel.getId(), at, page)
                : before == null ? repository.findByChannelIdOrderByIdDesc(channel.getId(), page)
                : repository.findByChannelIdAndIdLessThanOrderByIdDesc(channel.getId(), before, page);
        boolean hasMore = newest.size() > limit;
        List<ProjectChatMessage> visible = newest.stream().limit(limit).toList();
        Map<RichTextMention, String> names = currentNames(visible);
        List<ChatMessageResponse> messages = new ArrayList<>();
        visible.forEach(msg -> messages.add(toResponse(msg, names)));
        Collections.reverse(messages);
        Long nextBefore = hasMore ? messages.get(0).id() : null;
        return new ChatHistoryResponse(messages, nextBefore, hasMore);
    }

    @Transactional(readOnly = true)
    public ChatMessageResponse get(User caller, Long projectId, Long channelId, Long messageId) {
        requireMember(caller, projectId);
        var channel = channels.resolve(projectId, channelId);
        return toResponse(requireMessage(projectId, channel.getId(), messageId));
    }

    @Transactional
    public ChatMessageResponse send(User caller, Long projectId, JsonNode content) {
        return send(caller, projectId, null, content);
    }

    @Transactional
    public ChatMessageResponse send(User caller, Long projectId, Long channelId, JsonNode content) {
        ProjectAccessResult result = requireWriter(caller, projectId);
        var channel = channels.resolve(projectId, channelId);
        ChatChannelService.requireActive(channel);
        RichTextDocument body = parseBody(content);
        Set<Long> mentioned = mentions.newlyMentionedUserIds(result.project(), body, null);
        ProjectChatMessage msg = new ProjectChatMessage();
        msg.setProject(result.project());
        msg.setChannelId(channel.getId());
        msg.setAuthor(caller);
        msg.setAuthorName(AuditTarget.displayName(caller));
        msg.setContentJson(body.json());
        msg.setCreatedAt(Instant.now());
        ProjectChatMessage saved = repository.save(msg);
        ChatMessageResponse response = toResponse(saved);
        events.publishEvent(new ChatChanged("CREATED", projectId, channel.getId(), response, channel.isDefaultChannel()));
        publishMentions(result, caller, channel, saved.getId(), mentioned, body);
        return response;
    }

    @Transactional
    public ChatMessageResponse edit(User caller, Long projectId, Long messageId, JsonNode content) {
        return edit(caller, projectId, null, messageId, content);
    }

    @Transactional
    public ChatMessageResponse edit(User caller, Long projectId, Long channelId, Long messageId, JsonNode content) {
        ProjectAccessResult result = requireWriter(caller, projectId);
        var channel = channels.resolve(projectId, channelId);
        ChatChannelService.requireActive(channel);
        ProjectChatMessage msg = requireMessage(projectId, channel.getId(), messageId);
        if (msg.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Chat message not found.");
        }
        requireAuthor(caller, msg);
        RichTextDocument body = parseBody(content);
        if (!body.json().equals(msg.getContentJson())) {
            RichTextDocument previous = richText.parse(msg.getContentJson());
            Set<Long> mentioned = mentions.newlyMentionedUserIds(result.project(), body, previous);
            msg.setContentJson(body.json());
            msg.setEditedAt(Instant.now());
            ChatMessageResponse response = toResponse(msg);
            events.publishEvent(new ChatChanged("EDITED", projectId, channel.getId(), response, channel.isDefaultChannel()));
            publishMentions(result, caller, channel, msg.getId(), mentioned, body);
            return response;
        }
        return toResponse(msg);
    }

    @Transactional
    public ChatMessageResponse delete(User caller, Long projectId, Long messageId) {
        return delete(caller, projectId, null, messageId);
    }

    @Transactional
    public ChatMessageResponse delete(User caller, Long projectId, Long channelId, Long messageId) {
        ProjectAccessResult result = requireWriter(caller, projectId);
        var channel = channels.resolve(projectId, channelId);
        ChatChannelService.requireActive(channel);
        ProjectChatMessage msg = requireMessage(projectId, channel.getId(), messageId);
        // Check first: a repeated delete is a no-op only for someone allowed to delete it.
        requireAuthorOrModerator(caller, result, msg);
        if (msg.getDeletedAt() != null) return toResponse(msg);
        msg.setDeletedAt(Instant.now());
        msg.setContentJson(null);
        ChatMessageResponse response = toResponse(msg);
        events.publishEvent(new ChatChanged("DELETED", projectId, channel.getId(), response, channel.isDefaultChannel()));
        return response;
    }

    /** Tells the newly mentioned people; NotificationListener drops the author and non-members. */
    private void publishMentions(ProjectAccessResult result, User caller, ProjectChatChannel channel, Long messageId,
                                 Set<Long> mentioned, RichTextDocument body) {
        if (!mentioned.isEmpty()) {
            events.publishEvent(new ProjectChatMentioned(result.project(), caller, messageId, mentioned,
                    body.plainText(), channel.getId(), channel.getName()));
        }
    }

    private RichTextDocument parseBody(JsonNode content) {
        if (content == null) throw new InvalidRichTextException("The text is not a valid document.");
        RichTextDocument body = richText.parse(content.toString());
        if (body.isEmpty()) throw new InvalidRichTextException("A chat message cannot be empty.");
        if (body.plainText().length() > MAX_LENGTH) {
            throw new InvalidRichTextException("A chat message can have at most " + MAX_LENGTH + " characters.");
        }
        return body;
    }

    /** Workspace admins without project membership cannot read or write project chat. */
    private ProjectAccessResult requireMember(User caller, Long projectId) {
        ProjectAccessResult result = access.require(projectId, caller, ProjectPermission.VIEW_WORK);
        if (result.projectMember() == null) throw new AccessDeniedException("Project membership required.");
        return result;
    }

    private ProjectAccessResult requireWriter(User caller, Long projectId) {
        ProjectAccessResult result = access.requireActive(projectId, caller, ProjectPermission.COMMENT);
        if (result.projectMember() == null) throw new AccessDeniedException("Project membership required.");
        return result;
    }

    private ProjectChatMessage requireMessage(Long projectId, Long channelId, Long messageId) {
        return repository.findByIdAndProjectIdAndChannelId(messageId, projectId, channelId)
                .orElseThrow(() -> new ResourceNotFoundException("Chat message not found."));
    }

    private static boolean isAuthor(User caller, ProjectChatMessage msg) {
        return msg.getAuthor() != null && caller.getId().equals(msg.getAuthor().getId());
    }

    private static void requireAuthor(User caller, ProjectChatMessage msg) {
        if (!isAuthor(caller, msg)) {
            throw new AccessDeniedException("Only the author may edit this message.");
        }
    }

    private static void requireAuthorOrModerator(User caller, ProjectAccessResult result, ProjectChatMessage msg) {
        if (!isAuthor(caller, msg) && !result.can(ProjectPermission.MODERATE_COMMENTS)) {
            throw new AccessDeniedException("Only the author or a moderator may delete this message.");
        }
    }

    private ChatMessageResponse toResponse(ProjectChatMessage msg) {
        return toResponse(msg, currentNames(List.of(msg)));
    }

    private ChatMessageResponse toResponse(ProjectChatMessage msg, Map<RichTextMention, String> names) {
        JsonNode content = null;
        List<ChatMessageResponse.MentionName> mentionNames = new ArrayList<>();
        if (msg.getContentJson() != null) {
            RichTextDocument body = richText.parse(msg.getContentJson());
            content = mapper.readTree(body.json());
            for (RichTextMention mention : body.mentions()) {
                mentionNames.add(new ChatMessageResponse.MentionName(
                        mention.kind().json(), mention.id(), names.get(mention)));
            }
        }
        return new ChatMessageResponse(msg.getId(), msg.getProject().getId(), msg.getChannelId(),
                msg.getAuthor() == null ? null : msg.getAuthor().getId(), msg.getAuthorName(),
                content, msg.getCreatedAt(), msg.getEditedAt(), msg.getDeletedAt() != null, mentionNames);
    }

    /** Resolve names in two batched queries per history page, not one lookup per message. */
    private Map<RichTextMention, String> currentNames(List<ProjectChatMessage> messages) {
        Set<Long> userIds = new HashSet<>();
        Set<Long> teamIds = new HashSet<>();
        for (ProjectChatMessage msg : messages) {
            if (msg.getContentJson() == null) continue;
            RichTextDocument body = richText.parse(msg.getContentJson());
            userIds.addAll(body.userIds());
            teamIds.addAll(body.teamIds());
        }
        Map<RichTextMention, String> names = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : users.findAllById(userIds)) {
                names.put(RichTextMention.user(user.getId()), AuditTarget.displayName(user));
            }
        }
        if (!teamIds.isEmpty()) {
            for (Team team : teams.findAllById(teamIds)) {
                names.put(RichTextMention.team(team.getId()), team.getName());
            }
        }
        return names;
    }
}
