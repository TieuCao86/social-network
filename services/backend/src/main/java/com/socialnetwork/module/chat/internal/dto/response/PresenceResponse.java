package com.socialnetwork.module.chat.internal.dto.response;

import java.time.Instant;
import java.util.UUID;

/** online: đang mở web/app. lastSeenAt: lần cuối rời đi (null nếu chưa ghi nhận từ khi máy chủ khởi động) */
public record PresenceResponse(UUID userId, boolean online, Instant lastSeenAt) {}
