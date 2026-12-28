package com.socialnetwork.module.chat.internal.dto.response;

import java.time.Instant;
import java.util.UUID;

/** recalled = true: tin đã thu hồi, content và imageUrl luôn null */
public record MessageResponse(UUID messageId, UUID conversationId, UUID senderId, String content,
                              String imageUrl, boolean recalled, Instant createdAt) {}
