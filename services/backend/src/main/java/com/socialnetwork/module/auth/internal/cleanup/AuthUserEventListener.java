package com.socialnetwork.module.auth.internal.cleanup;

import com.socialnetwork.module.user.api.event.UserDeleted;
import com.socialnetwork.module.user.api.event.UserBanned;
import com.socialnetwork.module.user.api.event.UserPasswordChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Dọn dữ liệu auth theo sự kiện của user:
 * - UserDeleted         : xóa refresh token và OTP của user.
 * - UserPasswordChanged : thu hồi mọi refresh token (đá các thiết bị khác ra).
 */
@Component
@RequiredArgsConstructor
public class AuthUserEventListener {

    private final AuthDataCleaner cleaner;

    @ApplicationModuleListener
    public void onUserDeleted(UserDeleted event) {
        cleaner.purgeByUser(event.userId());
    }

    @ApplicationModuleListener
    public void onPasswordChanged(UserPasswordChanged event) {
        cleaner.revokeSessions(event.userId());
    }

    /** Bị khoá → đăng xuất mọi thiết bị (token truy cập hiện tại hết hạn sau ít phút) */
    @ApplicationModuleListener
    public void onBanned(UserBanned event) {
        cleaner.revokeSessions(event.userId());
    }
}