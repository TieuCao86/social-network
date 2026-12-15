package com.socialnetwork.module.post.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/posts")
@RequiredArgsConstructor
@Tag(
        name = "Post Domain",
        description = "APIs quản lý bài viết và media đi kèm"
)
public class PostController {

    private final PostService postService;

    /**
     * Tạo bài viết mới.
     */
    @Operation(summary = "Tạo bài viết mới (kèm media nếu có)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostResponse> createPost(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody PostCreateRequest request
    ) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UUID currentUserId =
                userDetails.getUserId();

        PostResponse response =
                postService.createPost(
                        currentUserId,
                        request
                );

        return ApiResponse.success(
                "Tạo bài viết thành công",
                response
        );
    }

    /**
     * Lấy Feed của user.
     */
    @Operation(summary = "Lấy Feed bài viết (có phân trang)")
    @GetMapping("/feed")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Page<PostResponse>> getFeed(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @ParameterObject
            @PageableDefault(
                    size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UUID currentUserId =
                userDetails.getUserId();

        Page<PostResponse> response =
                postService.getFeed(
                        currentUserId,
                        pageable
                );

        return ApiResponse.success(
                "Lấy bảng tin thành công",
                response
        );
    }

    /**
     * Lấy chi tiết bài viết.
     */
    @Operation(summary = "Lấy chi tiết bài viết theo ID")
    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<PostResponse> getPostById(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID id
    ) {
        UUID currentUserId =
                userDetails != null
                        ? userDetails.getUserId()
                        : null;

        PostResponse response =
                postService.getPostById(
                        id,
                        currentUserId
                );

        return ApiResponse.success(response);
    }

    /**
     * Lấy danh sách bài viết của một user.
     */
    @Operation(
            summary = "Lấy danh sách bài viết của 1 người dùng (có phân trang)"
    )
    @GetMapping("/user/{authorId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Page<PostResponse>> getUserPosts(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID authorId,
            @ParameterObject
            @PageableDefault(
                    size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        UUID currentUserId =
                userDetails != null
                        ? userDetails.getUserId()
                        : null;

        Page<PostResponse> response =
                postService.getUserPosts(
                        authorId,
                        currentUserId,
                        pageable
                );

        return ApiResponse.success(response);
    }

    /**
     * Xóa mềm bài viết.
     */
    @Operation(summary = "Xóa bài viết (Soft Delete - Dành cho chính chủ)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Void> deletePost(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID id
    ) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UUID currentUserId =
                userDetails.getUserId();

        postService.deletePost(
                id,
                currentUserId
        );

        return ApiResponse.success(
                "Xóa bài viết thành công",
                null
        );
    }
}