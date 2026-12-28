package com.socialnetwork.module.admin.internal.users;

import java.time.Instant;
import java.util.UUID;

public record AdminUserRow(
        UUID userId, String username, String fullName, String email, String phone,
        String role, String status, boolean emailVerified,
        Instant bannedUntil, String banReason, Instant createdAt,
        String avatarUrl
) {}
