package com.socialnetwork.module.chat.internal.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * Gói tin gửi qua /user/queue/messages.
 * type = MESSAGE | READ | TYPING | RECALL; chỉ các trường liên quan có giá trị.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatSocketMessage(
        String type,
        UUID conversationId,
        MessageResponse message,
        UUID userId,
        Instant readAt,
        Boolean typing,
        UUID messageId
) {
    public static ChatSocketMessage message(MessageResponse m) {
        return new ChatSocketMessage("MESSAGE", m.conversationId(), m, null, null, null, null);
    }

    public static ChatSocketMessage read(UUID conversationId, UUID readerId, Instant at) {
        return new ChatSocketMessage("READ", conversationId, null, readerId, at, null, null);
    }

    public static ChatSocketMessage typing(UUID conversationId, UUID userId, boolean typing) {
        return new ChatSocketMessage("TYPING", conversationId, null, userId, null, typing, null);
    }

    public static ChatSocketMessage recall(UUID conversationId, UUID messageId) {
        return new ChatSocketMessage("RECALL", conversationId, null, null, null, null, messageId);
    }
}
