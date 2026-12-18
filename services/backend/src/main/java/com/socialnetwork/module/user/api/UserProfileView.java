package com.socialnetwork.module.user.api;

import java.time.LocalDate;
import java.util.UUID;

/** Thông tin hồ sơ công khai của user. Cố ý KHÔNG có email, phone, role. */
public record UserProfileView(
        UUID userId,
        String username,
        UserStatus status,
        String fullName,
        UUID avatarFileId,
        UUID coverFileId,
        String bio,
        String website,
        String location,
        LocalDate birthDate
) {
}