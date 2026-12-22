package com.socialnetwork.module.notification.internal.dto.response;

import java.util.UUID;

public record NotificationActorResponse(UUID userId, String username, String fullName, String avatarUrl) {
}