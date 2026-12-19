package com.socialnetwork.module.post.internal.dto.request;

import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class PostUpdateRequest {

    @Size(max = 5000, message = "Nội dung bài viết không được vượt quá 5000 ký tự")
    private String content;

    @NotNull(message = "Chế độ hiển thị không được để trống")
    private PostVisibility visibility;

    @Valid
    @Size(max = 10, message = "Tối đa 10 ảnh/video")
    private List<PostMediaRequest> mediaList;
}
