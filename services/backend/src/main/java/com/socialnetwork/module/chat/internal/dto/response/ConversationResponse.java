package com.socialnetwork.module.chat.internal.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * @param peerReadAt lần cuối người kia mở cuộc trò chuyện: tin của mình có createdAt <= mốc này là "Đã xem"
 */
public record ConversationResponse(
        UUID conversationId,
        ChatPeerResponse peer,
        String lastMessagePreview,
        UUID lastSenderId,
        Instant lastMessageAt,
        long unreadCount,
        Instant peerReadAt
) {}
