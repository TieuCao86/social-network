package com.socialnetwork.module.user.internal.service;

import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.internal.dto.request.UserProfileUpdateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import com.socialnetwork.module.user.internal.dto.response.UserSearchResponse;
import com.socialnetwork.module.user.internal.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface UserService {

    UserResponse createUser(UserCreateRequest request);

    UserResponse getCurrentUserProfile(UUID userId);

    Page<UserSearchResponse> searchUsers(
            UUID currentUserId,
            String keyword,
            Pageable pageable
    );

    UserResponse updateProfile(
            UUID userId,
            UserProfileUpdateRequest request
    );

    /**
     * Xoá tài khoản (profile, setting, user) rồi phát event UserDeleted
     * để các module khác dọn dữ liệu của mình.
     */
    void deleteAccount(UUID userId);

    void resetPassword(UUID userId, String rawNewPassword);
}