package com.socialnetwork.module.story.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.story.internal.dto.request.StoryCreateRequest;
import com.socialnetwork.module.story.internal.dto.response.StoryGroupResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryViewerResponse;
import com.socialnetwork.module.story.internal.service.StoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/stories")
@RequiredArgsConstructor
@Tag(name = "Story", description = "Tin 24 giờ")
public class StoryController {

    private final StoryService storyService;

    @Operation(summary = "Đăng tin (ảnh/video hoặc chữ), tự hết hạn sau 24 giờ")
    @PostMapping
    public ApiResponse<StoryResponse> create(@AuthenticationPrincipal CustomUserDetails u,
                                             @Valid @RequestBody StoryCreateRequest req) {
        return ApiResponse.success(storyService.create(requireUser(u), req));
    }

    @Operation(summary = "Tin của mình, bạn bè và người mình theo dõi, gom theo người đăng")
    @GetMapping("/feed")
    public ApiResponse<List<StoryGroupResponse>> feed(@AuthenticationPrincipal CustomUserDetails u) {
        return ApiResponse.success(storyService.getFeed(requireUser(u)));
    }

    @Operation(summary = "Đánh dấu đã xem 1 tin")
    @PostMapping("/{id}/view")
    public ApiResponse<Void> view(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        storyService.markViewed(requireUser(u), id);
        return ApiResponse.success("Đã xem", null);
    }

    @Operation(summary = "Ai đã xem tin của mình")
    @GetMapping("/{id}/viewers")
    public ApiResponse<List<StoryViewerResponse>> viewers(@AuthenticationPrincipal CustomUserDetails u,
                                                          @PathVariable UUID id) {
        return ApiResponse.success(storyService.getViewers(requireUser(u), id));
    }

    @Operation(summary = "Xoá tin của mình")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        storyService.delete(requireUser(u), id);
        return ApiResponse.success("Đã xoá tin", null);
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return u.getUserId();
    }
}
