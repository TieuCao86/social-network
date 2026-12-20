package com.socialnetwork.module.relationship.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.service.BlockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/relationships/blocks")
@RequiredArgsConstructor
@Tag(name = "Block", description = "Chặn / bỏ chặn người dùng")
public class BlockController {

    private final BlockService blockService;

    @Operation(summary = "Chặn người dùng", description = "Đồng thời huỷ kết bạn, lời mời và theo dõi theo cả hai chiều.")
    @PostMapping("/{userId}")
    public ApiResponse<Void> block(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID userId) {
        blockService.block(requireUser(u), userId);
        return ApiResponse.success("Đã chặn người dùng", null);
    }

    @Operation(summary = "Bỏ chặn người dùng")
    @DeleteMapping("/{userId}")
    public ApiResponse<Void> unblock(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID userId) {
        blockService.unblock(requireUser(u), userId);
        return ApiResponse.success("Đã bỏ chặn", null);
    }

    @Operation(summary = "Danh sách người mình đã chặn")
    @GetMapping
    public ApiResponse<Page<UserCardResponse>> list(
            @AuthenticationPrincipal CustomUserDetails u,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ApiResponse.success(blockService.getBlockedUsers(requireUser(u), pageable));
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        return u.getUserId();
    }
}