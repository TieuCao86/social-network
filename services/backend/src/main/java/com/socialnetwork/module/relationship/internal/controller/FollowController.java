package com.socialnetwork.module.relationship.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.relationship.internal.dto.response.FollowResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.service.FollowService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/relationships/follows")
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    // ============================================================
    // ACTIONS
    // ============================================================

    /** POST /api/relationships/follows/{targetUserId} */
    @PostMapping("/{targetUserId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FollowResponse> follow(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID targetUserId
    ) {
        FollowResponse response = followService.follow(requireUser(userDetails), targetUserId);
        return ApiResponse.success("Theo dõi người dùng thành công.", response);
    }

    /** DELETE /api/relationships/follows/{targetUserId} */
    @DeleteMapping("/{targetUserId}")
    public ApiResponse<Void> unfollow(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID targetUserId
    ) {
        followService.unfollow(requireUser(userDetails), targetUserId);
        return ApiResponse.success("Đã bỏ theo dõi người dùng.");
    }

    /** GET /api/relationships/follows/{targetUserId}/status */
    @GetMapping("/{targetUserId}/status")
    public ApiResponse<Boolean> isFollowing(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID targetUserId
    ) {
        return ApiResponse.success(followService.isFollowing(requireUser(userDetails), targetUserId));
    }

    // ============================================================
    // LISTS (thẻ người dùng)
    // ============================================================

    /** GET /api/relationships/follows/following?page=0&size=20 — người mình đang theo dõi */
    @GetMapping("/following")
    public ApiResponse<Page<UserCardResponse>> getFollowing(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ApiResponse.success(followService.getFollowing(requireUser(userDetails), pageable));
    }

    /** GET /api/relationships/follows/followers?page=0&size=20 — người đang theo dõi mình */
    @GetMapping("/followers")
    public ApiResponse<Page<UserCardResponse>> getFollowers(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ApiResponse.success(followService.getFollowers(requireUser(userDetails), pageable));
    }

    // ============================================================
    // COUNT
    // ============================================================

    /** GET /api/relationships/follows/following/count */
    @GetMapping("/following/count")
    public ApiResponse<Long> countFollowing(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(followService.countFollowing(requireUser(userDetails)));
    }

    /** GET /api/relationships/follows/followers/count */
    @GetMapping("/followers/count")
    public ApiResponse<Long> countFollowers(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(followService.countFollowers(requireUser(userDetails)));
    }

    // ============================================================

    private static UUID requireUser(CustomUserDetails userDetails) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userDetails.getUserId();
    }
}