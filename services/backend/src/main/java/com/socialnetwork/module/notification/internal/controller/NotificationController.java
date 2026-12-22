package com.socialnetwork.module.notification.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.notification.internal.dto.request.PushTokenRequest;
import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.push.DeviceTokenService;
import com.socialnetwork.module.notification.internal.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notification", description = "Thông báo và push token")
public class NotificationController {

    private final NotificationService notificationService;
    private final DeviceTokenService deviceTokenService;

    @Operation(summary = "Danh sách thông báo (cursor). Trang đầu bỏ trống cursor.")
    @GetMapping
    public ApiResponse<CursorPage<NotificationResponse>> list(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ApiResponse.success(notificationService.getNotifications(requireUser(u), cursor, size));
    }

    @Operation(summary = "Số thông báo chưa đọc")
    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal CustomUserDetails u) {
        return ApiResponse.success(notificationService.getUnreadCount(requireUser(u)));
    }

    @Operation(summary = "Đánh dấu 1 thông báo đã đọc")
    @PatchMapping("/{id}/read")
    public ApiResponse<Void> markRead(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        notificationService.markAsRead(requireUser(u), id);
        return ApiResponse.success("Đã đánh dấu đã đọc", null);
    }

    @Operation(summary = "Đánh dấu tất cả đã đọc")
    @PatchMapping("/read-all")
    public ApiResponse<Integer> markAllRead(@AuthenticationPrincipal CustomUserDetails u) {
        return ApiResponse.success(notificationService.markAllAsRead(requireUser(u)));
    }

    @Operation(summary = "Đăng ký Expo push token của thiết bị")
    @PostMapping("/push-tokens")
    public ApiResponse<Void> registerPushToken(
            @AuthenticationPrincipal CustomUserDetails u,
            @Valid @RequestBody PushTokenRequest request
    ) {
        deviceTokenService.register(requireUser(u), request.token(), request.platform());
        return ApiResponse.success("Đã đăng ký thiết bị", null);
    }

    @Operation(summary = "Huỷ push token (khi đăng xuất)")
    @DeleteMapping("/push-tokens")
    public ApiResponse<Void> unregisterPushToken(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam String token
    ) {
        deviceTokenService.unregister(requireUser(u), token);
        return ApiResponse.success("Đã huỷ thiết bị", null);
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        return u.getUserId();
    }
}