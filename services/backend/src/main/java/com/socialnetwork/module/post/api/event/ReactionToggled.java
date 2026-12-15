package com.socialnetwork.module.post.api.event;

import com.socialnetwork.module.post.api.ReactionType;

import java.time.Instant;
import java.util.UUID;

/**
 * user vừa thả, đổi hoặc gỡ reaction trên bài viết.
 *
 * @param previousType loại trước đó, null nếu trước đó chưa reaction
 * @param currentType  loại hiện tại, null nếu vừa gỡ reaction
 */
public record ReactionToggled(
        UUID postId,
        UUID postAuthorId,
        UUID userId,
        ReactionType previousType,
        ReactionType currentType,
        Instant occurredAt
) {

    /** Lần đầu thả reaction (không tính đổi loại hay gỡ). */
    public boolean isAdded() {
        return previousType == null && currentType != null;
    }

    public boolean isRemoved() {
        return currentType == null;
    }
}
