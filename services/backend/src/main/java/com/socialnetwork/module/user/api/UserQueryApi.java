package com.socialnetwork.module.user.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy vấn chỉ đọc về user cho các module khác.
 */
public interface UserQueryApi {

    /** Tìm theo email hoặc số điện thoại (dùng cho đăng nhập). */
    Optional<UserCredentials> findCredentialsByLogin(String emailOrPhone);

    /** Tìm theo id (dùng khi làm mới token, để đọc lại role/status hiện tại). */
    Optional<UserCredentials> findCredentialsById(UUID userId);

    Optional<UserSummary> findSummary(UUID userId);

    /**
     * Lấy theo lô (2 query cho cả danh sách: users + user_profiles).
     * Id không tồn tại sẽ không có trong map.
     */
    Map<UUID, UserSummary> findSummaries(Collection<UUID> userIds);

    Optional<UserProfileView> findProfile(UUID userId);
}