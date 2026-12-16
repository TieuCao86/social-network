package com.socialnetwork.module.user.api.event;

import java.time.Instant;
import java.util.UUID;

/** User vừa đổi hoặc đặt lại mật khẩu. Module auth nghe để thu hồi các phiên đăng nhập. */
public record UserPasswordChanged(
        UUID userId,
        Instant occurredAt
) {
}