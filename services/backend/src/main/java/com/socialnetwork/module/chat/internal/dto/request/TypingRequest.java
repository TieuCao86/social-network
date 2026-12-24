package com.socialnetwork.module.chat.internal.dto.request;

import java.util.UUID;

/** Frame STOMP gửi tới /app/chat.typing */
public record TypingRequest(UUID conversationId, boolean typing) {}
