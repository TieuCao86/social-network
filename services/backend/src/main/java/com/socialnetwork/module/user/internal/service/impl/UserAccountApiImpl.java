package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.module.user.api.UserAccountApi;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import com.socialnetwork.module.user.internal.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Cửa công khai cho module khác (auth) đăng ký tài khoản.
 * Tách riêng khỏi UserServiceImpl để mock UserService trong test không làm mất bean này.
 */
@Service
@RequiredArgsConstructor
public class UserAccountApiImpl implements UserAccountApi {

    private final UserService userService;

    @Override
    public UserResponse register(UserCreateRequest request) {
        return userService.createUser(request);
    }

    @Override
    public void resetPassword(UUID userId, String rawNewPassword) {
        userService.resetPassword(userId, rawNewPassword);
    }
}
