package com.socialnetwork.module.comment.api.event;

import java.time.Instant;
import java.util.UUID;

/** Một comment vừa bị xoá mềm bởi tác giả. */
public record CommentDeleted(
        UUID commentId,
        UUID postId,
        UUID authorId,
        Instant occurredAt
) {
}
