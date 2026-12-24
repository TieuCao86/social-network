package com.socialnetwork.module.chat.internal.dto.response;

import java.util.UUID;

/** Người còn lại trong cuộc trò chuyện */
public record ChatPeerResponse(UUID userId, String username, String fullName, String avatarUrl) {}
