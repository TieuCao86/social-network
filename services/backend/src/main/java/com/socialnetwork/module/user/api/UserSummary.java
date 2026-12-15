package com.socialnetwork.module.user.api;

import java.util.UUID;

/**
 * Thông tin hiển thị tối thiểu của một user (tác giả bài viết, comment, reaction...).
 */
public record UserSummary(
        UUID userId,
        String username,
        String fullName,
        UUID avatarFileId
) {
}
