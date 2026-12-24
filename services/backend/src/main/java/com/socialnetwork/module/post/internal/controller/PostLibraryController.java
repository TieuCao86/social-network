package com.socialnetwork.module.post.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.service.PostLibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
@Tag(name = "Post library", description = "Lưu bài và tìm bài")
public class PostLibraryController {

    private final PostLibraryService libraryService;

    @Operation(summary = "Tìm bài theo nội dung (full-text). cursor = offset của trang sau.")
    @GetMapping("/search")
    public ApiResponse<CursorPage<PostResponse>> search(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam String q,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(libraryService.search(requireUser(u), q, cursor, size));
    }

    @Operation(summary = "Bài đã lưu (lưu gần nhất trước)")
    @GetMapping("/saved")
    public ApiResponse<CursorPage<PostResponse>> saved(
            @AuthenticationPrincipal CustomUserDetails u,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(libraryService.getSaved(requireUser(u), cursor, size));
    }

    @Operation(summary = "Lưu bài")
    @PutMapping("/{id}/save")
    public ApiResponse<Void> save(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        libraryService.save(requireUser(u), id);
        return ApiResponse.success("Đã lưu bài viết", null);
    }

    @Operation(summary = "Bỏ lưu bài")
    @DeleteMapping("/{id}/save")
    public ApiResponse<Void> unsave(@AuthenticationPrincipal CustomUserDetails u, @PathVariable UUID id) {
        libraryService.unsave(requireUser(u), id);
        return ApiResponse.success("Đã bỏ lưu bài viết", null);
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return u.getUserId();
    }
}
