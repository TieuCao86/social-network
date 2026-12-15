package com.socialnetwork.module.post.internal.dto.response;

import com.socialnetwork.module.post.api.ReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Thông tin người dùng đã bày tỏ cảm xúc")
public class ReactionUserResponse {

    @Schema(description = "ID của lượt reaction")
    private UUID reactionId;

    @Schema(description = "ID người dùng")
    private UUID userId;

    @Schema(description = "Username người dùng", example = "john_doe")
    private String username;

    @Schema(description = "Họ và tên hiển thị (null nếu chưa cập nhật hồ sơ)", example = "Nguyễn Văn A")
    private String fullName;

    @Schema(description = "Đường dẫn ảnh đại diện (null nếu chưa có)",
            example = "/api/files/3fa85f64-5717-4562-b3fc-2c963f66afa6")
    private String avatarUrl;

    @Schema(description = "Loại cảm xúc đã chọn", example = "LIKE")
    private ReactionType reactionType;

    @Schema(description = "Thời điểm bày tỏ cảm xúc")
    private Instant createdAt;
}