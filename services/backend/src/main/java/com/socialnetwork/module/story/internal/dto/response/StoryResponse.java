package com.socialnetwork.module.story.internal.dto.response;

import com.socialnetwork.module.story.internal.entity.StoryMediaType;

import java.time.Instant;
import java.util.UUID;

/** viewCount chỉ có giá trị với tin của chính mình (người khác nhận null) */
public record StoryResponse(
        UUID storyId,
        UUID authorId,
        String mediaUrl,
        StoryMediaType mediaType,
        String caption,
        String background,
        Instant createdAt,
        Instant expiresAt,
        boolean viewedByMe,
        Long viewCount
) {}
