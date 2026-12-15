package com.socialnetwork.module.auth.internal.service;

import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;

public interface AuthService {

    AuthResult login(LoginRequest request);

    UserResponse register(UserCreateRequest request);
}