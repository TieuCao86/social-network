package com.socialnetwork.module.post.api.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Các bài viết vừa bị XOÁ VĨNH VIỄN (không phải xoá mềm status = DELETED),
 * ví dụ khi tác giả xoá tài khoản. Module comment nghe event này để xoá
 * comment của các bài đó (thay cho FK comments.post_id ON DELETE CASCADE).
 */
public record PostsPurged(
        UUID authorId,
        List<UUID> postIds,
        Instant occurredAt
) {
}
