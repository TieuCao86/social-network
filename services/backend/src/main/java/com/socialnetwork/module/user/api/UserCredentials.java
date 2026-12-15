package com.socialnetwork.module.user.api;

import java.util.UUID;

/**
 * Dữ liệu cần cho đăng nhập. Chỉ module auth nên dùng (có password hash).
 */
public record UserCredentials(
        UUID userId,
        String username,
        String passwordHash,
        UserRole role,
        UserStatus status
) {
}
