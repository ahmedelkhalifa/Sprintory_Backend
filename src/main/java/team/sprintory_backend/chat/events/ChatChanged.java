package team.sprintory_backend.chat.events;

import team.sprintory_backend.chat.dto.ChatMessageResponse;

/** Immutable snapshot; emitted in the action transaction and broadcast AFTER_COMMIT. */
public record ChatChanged(String type, Long projectId, Long channelId,
                          ChatMessageResponse message, boolean defaultChannel) {}
