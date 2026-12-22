package com.socialnetwork.module.notification.internal.dto.response;

import com.socialnetwork.module.notification.internal.entity.NotificationType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class NotificationResponse {
    private UUID id;
    private NotificationType type;
    private NotificationActorResponse actor;
    /** Số người trong nhóm (>= 1) */
    private int actorCount;
    /** Bài viết hoặc người dùng, tuỳ type */
    private UUID referenceId;
    private String content;
    private boolean read;
    private Instant createdAt;
}