package com.socialnetwork.module.post.api;

import java.util.UUID;

/**
 * Truy vấn chỉ đọc về bài viết cho các module khác.
 */
public interface PostQueryApi {

    /**
     * Bài viết phải tồn tại, ACTIVE và viewer được phép xem.
     * Nếu không: ném BusinessException(RESOURCE_NOT_FOUND) (404, không lộ việc bài tồn tại).
     *
     * @param viewerId id người xem, null nếu chưa đăng nhập
     */
    PostRef requireViewablePost(UUID viewerId, UUID postId);

    /**
     * Số bài ACTIVE của authorId mà viewerId được phép xem
     * (cùng quy tắc với PostAccessPolicy.visibleLevels).
     *
     * @param viewerId null nếu chưa đăng nhập
     */
    long countVisiblePosts(UUID viewerId, UUID authorId);
}
