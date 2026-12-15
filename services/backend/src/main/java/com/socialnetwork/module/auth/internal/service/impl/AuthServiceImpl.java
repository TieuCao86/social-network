package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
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

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserQueryApi userQueryApi;
    private final UserAccountApi userAccountApi;

    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public AuthResult login(LoginRequest request) {

        UserCredentials user = userQueryApi
                .findCredentialsByLogin(request.getPhoneOrEmail())
                .orElseThrow(() ->
                        new BusinessException(
                                ErrorCode.INVALID_CREDENTIALS
                        )
                );

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.passwordHash()
        )) {
            throw new BusinessException(
                    ErrorCode.INVALID_CREDENTIALS
            );
        }

        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(
                    ErrorCode.USER_NOT_ACTIVE
            );
        }

        String accessToken = jwtTokenProvider.generateToken(
                user.userId(),
                user.username(),
                user.role(),
                user.status()
        );

        return AuthResult.builder()
                .userId(user.userId())
                .username(user.username())
                .accessToken(accessToken)
                .build();
    }

    @Override
    public UserResponse register(UserCreateRequest request) {

        return userAccountApi.register(request);
    }
}
