package com.socialnetwork.module.auth.internal.cleanup;

import com.socialnetwork.module.auth.internal.repository.PasswordResetOtpRepository;
import com.socialnetwork.module.auth.internal.repository.RefreshTokenRepository;
import com.socialnetwork.module.user.api.event.UserDeleted;
import com.socialnetwork.module.user.api.event.UserPasswordChanged;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthUserEventListenerTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordResetOtpRepository otpRepository;

    private AuthUserEventListener listener() {
        return new AuthUserEventListener(new AuthDataCleaner(refreshTokenRepository, otpRepository));
    }

    @Test
    @DisplayName("Đổi mật khẩu - thu hồi mọi refresh token của user (đăng xuất mọi thiết bị)")
    void passwordChanged_RevokesAllSessions() {
        UUID userId = UUID.randomUUID();

        listener().onPasswordChanged(new UserPasswordChanged(userId, Instant.now()));

        verify(refreshTokenRepository).revokeAllByUser(eq(userId), any(Instant.class));
        verify(refreshTokenRepository, never()).deleteAllByUser(any());
        verifyNoInteractions(otpRepository);
    }

    @Test
    @DisplayName("Xóa tài khoản - xóa hẳn refresh token và OTP")
    void userDeleted_PurgesTokensAndOtp() {
        UUID userId = UUID.randomUUID();

        listener().onUserDeleted(new UserDeleted(userId, Instant.now()));

        verify(refreshTokenRepository).deleteAllByUser(userId);
        verify(otpRepository).deleteAllByUser(userId);
    }
}
