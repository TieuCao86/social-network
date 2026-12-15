package com.socialnetwork.module.post.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.post.internal.dto.request.ReactionRequest;
import com.socialnetwork.module.post.internal.dto.response.ReactionResponse;
import com.socialnetwork.module.post.internal.dto.response.ReactionUserResponse;
import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.internal.service.PostReactionService;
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
        name = "Post Reaction Domain",
        description = "APIs quản lý reaction của bài viết"
)
public class PostReactionController {

    private final PostReactionService postReactionService;

    /**
     * React / Unreact / Đổi reaction
     *
     * POST /api/posts/{postId}/reactions
     */
    @Operation(
            summary = "Thả, hủy hoặc thay đổi reaction của bài viết"
    )
    @PostMapping("/{postId}/reactions")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<ReactionResponse> toggleReaction(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID postId,
            @Valid @RequestBody ReactionRequest request
    ) {

        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UUID currentUserId = userDetails.getUserId();

        ReactionResponse response =
                postReactionService.toggleReaction(
                        postId,
                        currentUserId,
                        request.getType()
                );

        return ApiResponse.success(
                "Cập nhật reaction thành công",
                response
        );
    }

    /**
     * Lấy danh sách user đã reaction bài viết
     *
     * GET /api/posts/{postId}/reactions
     *
     * Có thể filter:
     *
     * GET /api/posts/{postId}/reactions?type=LOVE
     */
    @Operation(
            summary = "Lấy danh sách người đã reaction bài viết"
    )
    @GetMapping("/{postId}/reactions")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Page<ReactionUserResponse>> getPostReactions(
            @AuthenticationPrincipal CustomUserDetails userDetails,

            @PathVariable UUID postId,

            @RequestParam(required = false)
            ReactionType type,

            @ParameterObject
            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {

        // Endpoint này public: khách chưa đăng nhập có viewerId = null
        UUID viewerId =
                userDetails != null
                        ? userDetails.getUserId()
                        : null;

        Page<ReactionUserResponse> response =
                postReactionService.getPostReactions(
                        postId,
                        viewerId,
                        type,
                        pageable
                );

        return ApiResponse.success(response);
    }
}