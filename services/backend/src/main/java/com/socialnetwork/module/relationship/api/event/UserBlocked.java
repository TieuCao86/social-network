package com.socialnetwork.module.relationship.api.event;

import java.time.Instant;
import java.util.UUID;

/**
 * blocker vừa chặn blocked.
 * Phát từ chức năng chặn (chưa có endpoint chặn ở thời điểm tạo event).
 */
public record UserBlocked(
        UUID blockerId,
        UUID blockedId,
        Instant occurredAt
) {
}
