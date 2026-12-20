package com.socialnetwork.module.relationship.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.service.FriendshipService;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/relationships")
@RequiredArgsConstructor
public class FriendshipController {

    private final FriendshipService friendshipService;

    // ============================================================
    // ACTIONS
    // ============================================================

    /** POST /api/relationships/friends/{targetUserId} */
    @PostMapping("/friends/{targetUserId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FriendshipResponse> sendRequest(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID targetUserId
    ) {
        FriendshipResponse data = friendshipService.sendRequest(requireUser(userDetails), targetUserId);
        return ApiResponse.success("Gửi lời mời kết bạn thành công.", data);
    }

    /** POST /api/relationships/friends/{requesterId}/accept */
    @PostMapping("/friends/{requesterId}/accept")
    public ApiResponse<FriendshipResponse> acceptRequest(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID requesterId
    ) {
        FriendshipResponse data = friendshipService.acceptRequest(requireUser(userDetails), requesterId);
        return ApiResponse.success("Đã chấp nhận lời mời kết bạn.", data);
    }

    /** DELETE /api/relationships/friends/{requesterId}/request */
    @DeleteMapping("/friends/{requesterId}/request")
    public ApiResponse<Void> rejectRequest(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID requesterId
    ) {
        friendshipService.rejectRequest(requireUser(userDetails), requesterId);
        return ApiResponse.success("Đã xóa lời mời kết bạn.");
    }

    /** DELETE /api/relationships/friends/{targetUserId}/cancel */
    @DeleteMapping("/friends/{targetUserId}/cancel")
    public ApiResponse<Void> cancelRequest(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID targetUserId
    ) {
        friendshipService.cancelRequest(requireUser(userDetails), targetUserId);
        return ApiResponse.success("Đã hủy lời mời kết bạn.");
    }

    /** DELETE /api/relationships/friends/{friendId} */
    @DeleteMapping("/friends/{friendId}")
    public ApiResponse<Void> unfriend(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID friendId
    ) {
        friendshipService.unfriend(requireUser(userDetails), friendId);
        return ApiResponse.success("Đã hủy kết bạn.");
    }

    // ============================================================
    // LISTS (trả thẻ người dùng: tên, avatar, số bạn chung)
    // ============================================================

    /** GET /api/relationships/friends?page=0&size=20 */
    @GetMapping("/friends")
    public ApiResponse<Page<UserCardResponse>> getFriends(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ApiResponse.success(friendshipService.getFriends(requireUser(userDetails), pageable));
    }

    /** GET /api/relationships/friends/requests/received */
    @GetMapping("/friends/requests/received")
    public ApiResponse<Page<UserCardResponse>> getReceivedRequests(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ApiResponse.success(friendshipService.getReceivedRequests(requireUser(userDetails), pageable));
    }

    /** GET /api/relationships/friends/requests/sent */
    @GetMapping("/friends/requests/sent")
    public ApiResponse<Page<UserCardResponse>> getSentRequests(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ApiResponse.success(friendshipService.getSentRequests(requireUser(userDetails), pageable));
    }

    /** GET /api/relationships/suggestions?limit=20 — bạn của bạn, nhiều bạn chung xếp trước */
    @GetMapping("/suggestions")
    public ApiResponse<List<UserCardResponse>> getSuggestions(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ApiResponse.success(friendshipService.getSuggestions(requireUser(userDetails), limit));
    }

    /** GET /api/relationships/friends/count */
    @GetMapping("/friends/count")
    public ApiResponse<Long> countFriends(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(friendshipService.countFriends(requireUser(userDetails)));
    }

    // ============================================================

    private static UUID requireUser(CustomUserDetails userDetails) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userDetails.getUserId();
    }
}