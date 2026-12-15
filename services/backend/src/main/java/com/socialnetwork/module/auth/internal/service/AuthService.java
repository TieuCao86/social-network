package com.socialnetwork.module.auth.internal.service;

import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;

import java.util.UUID;

public interface AuthService {

    AuthResult login(LoginRequest request, String clientType);

    AuthResult refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);

    void logoutAll(UUID userId);

    UserResponse register(UserCreateRequest request);
}