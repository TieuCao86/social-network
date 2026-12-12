package com.socialnetwork.common.security;

import com.socialnetwork.module.user.entity.UserRole;
import com.socialnetwork.module.user.entity.UserStatus;

import java.util.UUID;

/**
 * Dữ liệu đọc từ JWT. Dùng để dựng principal mà không cần query bảng users.
 */
public record JwtPayload(
        UUID userId,
        String username,
        UserRole role,
        UserStatus status
) {
}
