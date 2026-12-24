package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.auth.internal.security.LoginAttemptGuard;
import com.socialnetwork.module.user.api.UserAccountApi;
import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** refresh / logout / logout-all của AuthServiceImpl (login, register nằm ở AuthServiceImplTest). */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplRefreshLogoutTest {

    @Mock
    private UserQueryApi userQueryApi;

    @Mock
    private UserAccountApi userAccountApi;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private LoginAttemptGuard loginAttemptGuard;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    @DisplayName("refresh - xoay vòng refresh token và cấp access token mới từ thông tin user hiện tại")
    void refresh_Success() {
        UUID userId = UUID.randomUUID();
        UserCredentials user = new UserCredentials(userId, "alice", "hash", UserRole.USER, UserStatus.ACTIVE);
        Instant expiresAt = Instant.now().plus(Duration.ofDays(7));

        when(refreshTokenService.rotate("old-refresh"))
                .thenReturn(new RefreshTokenService.Rotation(
                        user, new RefreshTokenService.IssuedToken("new-refresh", expiresAt)));
        when(jwtTokenProvider.generateToken(userId, "alice", UserRole.USER, UserStatus.ACTIVE))
                .thenReturn("new-access");

        AuthResult result = authService.refresh("old-refresh");

        assertEquals(userId, result.getUserId());
        assertEquals("alice", result.getUsername());
        assertEquals("new-access", result.getAccessToken());
        assertEquals("new-refresh", result.getRefreshToken());
        assertEquals(expiresAt, result.getRefreshExpiresAt());
    }

    @Test
    @DisplayName("refresh - token bị thu hồi: ném lỗi, không cấp access token")
    void refresh_Revoked_NoAccessToken() {
        when(refreshTokenService.rotate("stolen"))
                .thenThrow(new BusinessException(ErrorCode.REFRESH_TOKEN_REVOKED));

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refresh("stolen"));

        assertEquals(ErrorCode.REFRESH_TOKEN_REVOKED, ex.getErrorCode());
        verify(jwtTokenProvider, never()).generateToken(any(), any(), any(), any());
    }

    @Test
    @DisplayName("refresh - token sai: ném REFRESH_TOKEN_INVALID")
    void refresh_Invalid() {
        when(refreshTokenService.rotate(null))
                .thenThrow(new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refresh(null));

        assertEquals(ErrorCode.REFRESH_TOKEN_INVALID, ex.getErrorCode());
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    @DisplayName("logout - thu hồi refresh token hiện tại")
    void logout_RevokesToken() {
        authService.logout("raw-token");

        verify(refreshTokenService).revoke("raw-token");
        verifyNoMoreInteractions(refreshTokenService);
    }

    @Test
    @DisplayName("logout-all - thu hồi mọi refresh token của user")
    void logoutAll_RevokesAll() {
        UUID userId = UUID.randomUUID();

        authService.logoutAll(userId);

        verify(refreshTokenService).revokeAllForUser(userId);
        verifyNoMoreInteractions(refreshTokenService);
    }

    @Test
    @DisplayName("login - X-Client-Type lạ được chuẩn hóa thành WEB")
    void login_UnknownClientType_NormalizedToWeb() {
        UUID userId = UUID.randomUUID();
        var request = new com.socialnetwork.module.auth.internal.dto.request.LoginRequest();
        request.setPhoneOrEmail("a@example.com");
        request.setPassword("Password123!");

        when(userQueryApi.findCredentialsByLogin("a@example.com")).thenReturn(java.util.Optional.of(
                new UserCredentials(userId, "a", "hash", UserRole.USER, UserStatus.ACTIVE)));
        when(passwordEncoder.matches("Password123!", "hash")).thenReturn(true);
        when(jwtTokenProvider.generateToken(userId, "a", UserRole.USER, UserStatus.ACTIVE)).thenReturn("jwt");
        when(refreshTokenService.issueNewFamily(userId, "WEB"))
                .thenReturn(new RefreshTokenService.IssuedToken("r", Instant.now().plus(Duration.ofDays(7))));

        authService.login(request, "SMART_TV");

        verify(refreshTokenService).issueNewFamily(userId, "WEB");
    }
}
