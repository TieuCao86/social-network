package com.socialnetwork.module.user.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Trạng thái tài khoản và cài đặt mà các module khác cần đọc:
 * xác minh email, khoá tài khoản, quyền riêng tư, bật/tắt thông báo, tra username.
 */
public interface UserAccountStateApi {

    /** true nếu tài khoản đăng ký bằng email và chưa xác minh (có cache, gọi được ở mọi request) */
    boolean isEmailVerificationPending(UUID userId);

    /** Email của tài khoản (chỉ trả khi có email) */
    Optional<String> findEmail(UUID userId);

    void markEmailVerified(UUID userId);

    /** Đang bị khoá thì trả thông tin; hết hạn khoá thì tự mở khoá và trả empty */
    Optional<BanInfo> findActiveBan(UUID userId);

    UserPrivacy findPrivacy(UUID userId);

    /** true nếu người dùng đã TẮT nhóm thông báo này trong Cài đặt (mặc định false = vẫn nhận) */
    boolean mutesNotification(UUID userId, NotificationCategory category);

    /** username (không phân biệt hoa thường) → userId; username không tồn tại sẽ không có trong map */
    Map<String, UUID> findIdsByUsernames(Collection<String> usernames);

    Optional<UUID> findIdByUsername(String username);
}
