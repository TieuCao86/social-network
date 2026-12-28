package com.socialnetwork.module.post.internal.dto.request;

import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class PostCreateRequest {

    @Size(
            max = 5000,
            message = "Nội dung bài viết không được vượt quá 5000 ký tự"
    )
    private String content;

    private PostVisibility visibility = PostVisibility.PUBLIC;

    @Valid
    private List<PostMediaRequest> mediaList;

    /** Chia sẻ bài này (nội dung và ảnh khi đó là tuỳ chọn) */
    private java.util.UUID sharedPostId;
}