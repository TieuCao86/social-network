package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.auth.internal.security.LoginAttemptGuard;
import com.socialnetwork.module.auth.internal.service.AuthService;
import com.socialnetwork.module.user.api.UserAccountApi;
import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserQueryApi userQueryApi;
    private final UserAccountApi userAccountApi;

    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    private final LoginAttemptGuard loginAttemptGuard;

    private final RefreshTokenService refreshTokenService;

    @Override
    public AuthResult login(LoginRequest request, String clientType) {
        String login = request.getPhoneOrEmail();
        loginAttemptGuard.checkNotLocked(login);

        UserCredentials user = userQueryApi.findCredentialsByLogin(login).orElse(null);

        // Sai tài khoản hay sai mật khẩu đều tính 1 lần sai và trả cùng một lỗi
        // (không để lộ tài khoản có tồn tại hay không)
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.passwordHash())) {
            loginAttemptGuard.recordFailure(login);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        loginAttemptGuard.reset(login);

        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(
                    ErrorCode.USER_NOT_ACTIVE
            );
        }

        String accessToken = jwtTokenProvider.generateToken(
                user.userId(), user.username(), user.role(), user.status());

        var refresh = refreshTokenService.issueNewFamily(
                user.userId(), normalizeClientType(clientType));

        return AuthResult.builder()
                .userId(user.userId())
                .username(user.username())
                .accessToken(accessToken)
                .refreshToken(refresh.raw())
                .refreshExpiresAt(refresh.expiresAt())
                .build();
    }

    @Override
    public UserResponse register(UserCreateRequest request) {

        return userAccountApi.register(request);
    }

    @Override
    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    @Override
    public void logoutAll(UUID userId) {
        refreshTokenService.revokeAllForUser(userId);
    }

    /** Chỉ nhận WEB hoặc MOBILE; giá trị lạ coi như WEB (khớp CHECK constraint trong V13). */
    private static String normalizeClientType(String clientType) {
        return "MOBILE".equalsIgnoreCase(clientType) ? "MOBILE" : "WEB";
    }

    @Override
    public AuthResult refresh(String raw) {
        var rotation = refreshTokenService.rotate(raw);
        UserCredentials u = rotation.user();
        String access = jwtTokenProvider.generateToken(u.userId(), u.username(), u.role(), u.status());
        return AuthResult.builder()
                .userId(u.userId()).username(u.username())
                .accessToken(access)
                .refreshToken(rotation.refreshToken().raw())
                .refreshExpiresAt(rotation.refreshToken().expiresAt())
                .build();
    }
}
