package com.socialnetwork.module.auth.internal.cleanup;

import com.socialnetwork.module.auth.internal.repository.PasswordResetOtpRepository;
import com.socialnetwork.module.auth.internal.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AuthDataCleaner {

    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetOtpRepository otpRepository;

    /** User bị xóa: xóa hết refresh token và OTP (thay cho ON DELETE CASCADE). */
    @Transactional
    public void purgeByUser(UUID userId) {
        refreshTokenRepository.deleteAllByUser(userId);
        otpRepository.deleteAllByUser(userId);
    }

    /** User đổi mật khẩu: thu hồi mọi phiên đăng nhập. */
    @Transactional
    public void revokeSessions(UUID userId) {
        refreshTokenRepository.revokeAllByUser(userId, Instant.now());
    }
}