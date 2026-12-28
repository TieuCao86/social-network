package com.socialnetwork.module.user.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/** Bấm vào "@username" trong bài viết / bình luận → web đổi username ra id để mở trang cá nhân */
@RestController
@RequestMapping("/api/users/by-username")
@RequiredArgsConstructor
public class UserLookupController {

    private final UserAccountStateApi accountState;

    @Operation(summary = "Tra userId theo username (không phân biệt hoa thường)")
    @GetMapping("/{username}")
    public ApiResponse<Map<String, UUID>> byUsername(@PathVariable String username) {
        UUID id = accountState.findIdByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        return ApiResponse.success(Map.of("userId", id));
    }
}
