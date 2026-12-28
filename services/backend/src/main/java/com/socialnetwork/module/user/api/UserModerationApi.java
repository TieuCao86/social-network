package com.socialnetwork.module.user.api;

import java.time.Instant;
import java.util.UUID;

/** Thao tác của admin trên tài khoản. Ghi nhật ký là việc của bên gọi. */
public interface UserModerationApi {

    /** until = null: khoá vĩnh viễn. Phát UserBanned để module auth đăng xuất mọi thiết bị. */
    void ban(UUID userId, Instant until, String reason);

    void unban(UUID userId);

    void changeRole(UUID userId, UserRole role);

    UserRole roleOf(UUID userId);
}
