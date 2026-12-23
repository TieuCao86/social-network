package com.socialnetwork.module.post.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.request.PostUpdateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
@Tag(name = "Post Domain", description = "APIs quản lý bài viết và media đi kèm")
public class PostController {

    private final PostService postService;

    // ============================================================
    // CREATE
    // ============================================================

    @Operation(summary = "Tạo bài viết mới (kèm media nếu có)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostResponse> createPost(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody PostCreateRequest request
    ) {
        UUID me = requireUserId(userDetails);

        return ApiResponse.success(
                "Tạo bài viết thành công",
                postService.createPost(me, request)
        );
    }

    // ============================================================
    // FEED (cursor)
    // ============================================================

    @Operation(
            summary = "Lấy bảng tin (phân trang cursor)",
            description = "Trang đầu bỏ trống cursor. Trang sau truyền nextCursor của trang trước. "
                    + "Gồm bài của mình, bạn bè (công khai + bạn bè) và người mình theo dõi (công khai); "
                    + "loại người bị chặn."
    )
    @GetMapping("/feed")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<CursorPage<PostResponse>> getFeed(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Parameter(description = "nextCursor của trang trước; bỏ trống cho trang đầu")
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size
    ) {
        UUID me = requireUserId(userDetails);

        return ApiResponse.success(
                "Lấy bảng tin thành công",
                postService.getFeed(me, cursor, size)
        );
    }

    // ============================================================
    // DETAIL
    // ============================================================

    @Operation(summary = "Lấy chi tiết bài viết theo ID")
    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<PostResponse> getPostById(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID id
    ) {
        return ApiResponse.success(
                postService.getPostById(id, userIdOrNull(userDetails))
        );
    }

    // ============================================================
    // USER POSTS (cursor)
    // ============================================================

    @Operation(summary = "Lấy bài viết của 1 người dùng (phân trang cursor)")
    @GetMapping("/user/{authorId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<CursorPage<PostResponse>> getUserPosts(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID authorId,
            @Parameter(description = "nextCursor của trang trước; bỏ trống cho trang đầu")
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.success(
                postService.getUserPosts(authorId, userIdOrNull(userDetails), cursor, size)
        );
    }

    // ============================================================
    // UPDATE
    // ============================================================

    @Operation(
            summary = "Sửa bài viết (chính chủ)",
            description = "Gửi đầy đủ nội dung, visibility và danh sách media theo thứ tự mới. "
                    + "Media không còn trong danh sách sẽ bị gỡ khỏi bài."
    )
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<PostResponse> updatePost(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID id,
            @Valid @RequestBody PostUpdateRequest request
    ) {
        UUID me = requireUserId(userDetails);

        return ApiResponse.success(
                "Cập nhật bài viết thành công",
                postService.updatePost(id, me, request)
        );
    }

    // ============================================================
    // DELETE
    // ============================================================

    @Operation(summary = "Xóa bài viết (xóa mềm, chính chủ)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Void> deletePost(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID id
    ) {
        UUID me = requireUserId(userDetails);

        postService.deletePost(id, me);

        return ApiResponse.success("Xóa bài viết thành công", null);
    }

    @Operation(
            summary = "Bài viết gợi ý (phân trang cursor)",
            description = "Bài công khai đang được quan tâm của người ngoài bạn bè/người đang theo dõi. "
                    + "Dùng khi bảng tin trống hoặc đã hết. Trang đầu bỏ trống cursor."
    )
    @GetMapping("/discover")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<CursorPage<PostResponse>> getDiscover(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size
    ) {
        UUID me = requireUserId(userDetails);

        return ApiResponse.success(
                "Lấy bài viết gợi ý thành công",
                postService.getDiscover(me, cursor, size)
        );
    }

    // ============================================================
    // HELPERS
    // ============================================================

    private static UUID requireUserId(CustomUserDetails userDetails) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userDetails.getUserId();
    }

    private static UUID userIdOrNull(CustomUserDetails userDetails) {
        return userDetails != null ? userDetails.getUserId() : null;
    }
}