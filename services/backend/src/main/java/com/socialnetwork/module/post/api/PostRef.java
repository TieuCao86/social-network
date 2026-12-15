package com.socialnetwork.module.post.api;

import java.util.UUID;

/** Tham chiếu tối thiểu tới một bài viết: id và tác giả. */
public record PostRef(
        UUID postId,
        UUID authorId
) {
}
