package com.socialnetwork.module.profile.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.profile.internal.dto.ProfileResponse;
import com.socialnetwork.module.profile.internal.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/profiles")
@RequiredArgsConstructor
@Tag(name = "Profile Domain", description = "Hồ sơ người dùng kèm thống kê trong một lần gọi")
public class ProfileController {

    private final ProfileService profileService;

    @Operation(summary = "Hồ sơ của chính mình")
    @GetMapping("/me")
    public ApiResponse<ProfileResponse> getMyProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        UUID me = requireUser(userDetails);
        return ApiResponse.success("Lấy hồ sơ thành công", profileService.getProfile(me, me));
    }

    @Operation(summary = "Hồ sơ của người dùng khác")
    @GetMapping("/{userId}")
    public ApiResponse<ProfileResponse> getProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID userId
    ) {
        return ApiResponse.success(
                "Lấy hồ sơ thành công",
                profileService.getProfile(requireUser(userDetails), userId)
        );
    }

    private static UUID requireUser(CustomUserDetails userDetails) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userDetails.getUserId();
    }
}
