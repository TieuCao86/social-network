package com.socialnetwork.module.comment.api.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Một comment (hoặc reply) vừa được tạo.
 *
 * @param parentCommentId id comment cha, null nếu là comment gốc
 * @param parentAuthorId  tác giả comment cha, null nếu là comment gốc
 */
public record CommentCreated(
        UUID commentId,
        UUID postId,
        UUID postAuthorId,
        UUID authorId,
        UUID parentCommentId,
        UUID parentAuthorId,
        Instant occurredAt
) {

    public boolean isReply() {
        return parentCommentId != null;
    }
}
