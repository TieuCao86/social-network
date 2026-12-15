package com.socialnetwork.module.user.api.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Tài khoản user vừa bị xoá khỏi module user.
 *
 * <p>Thay cho ON DELETE CASCADE: mỗi module nghe event này (AFTER_COMMIT)
 * và tự xoá dữ liệu của mình gắn với userId.
 */
public record UserDeleted(
        UUID userId,
        Instant occurredAt
) {
}
