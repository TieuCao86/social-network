package com.socialnetwork.module.story.internal.dto.request;

import com.socialnetwork.module.story.internal.entity.StoryMediaType;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Tin ảnh/video: fileId + mediaType (caption tuỳ chọn).
 * Tin chữ: caption + background, không có fileId.
 */
public record StoryCreateRequest(
        UUID fileId,
        StoryMediaType mediaType,
        @Size(max = 250, message = "Nội dung tin tối đa 250 ký tự")
        String caption,
        @Pattern(regexp = "^[a-z0-9-]{1,20}$", message = "Nền không hợp lệ")
        String background
) {}
