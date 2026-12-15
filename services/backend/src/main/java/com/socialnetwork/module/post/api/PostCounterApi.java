package com.socialnetwork.module.post.api;

import java.util.UUID;

/**
 * Cập nhật bộ đếm comment trên bài viết.
 *
 * <p>Được gọi từ listener của module comment khi nhận CommentCreated/CommentDeleted
 * (@ApplicationModuleListener, sau commit). Mỗi event được ghi ở bảng event_publication,
 * nên nếu cập nhật lỗi, event được gửi lại và bộ đếm vẫn khớp dữ liệu (nhất quán sau).
 */
public interface PostCounterApi {

    /**
     * Tăng comment_count nguyên tử, chỉ khi bài còn ACTIVE.
     * Bài đã bị xoá trong lúc chờ event: bỏ qua (không ném lỗi, nếu ném thì event
     * sẽ bị gửi lại mãi mà không bao giờ thành công).
     */
    void incrementCommentCount(UUID postId);

    /** Giảm comment_count nguyên tử, không xuống dưới 0. */
    void decrementCommentCount(UUID postId);

    /**
     * Trừ comment_count đi {@code amount} cùng lúc (nguyên tử, không xuống dưới 0),
     * dùng sau khi xoá hàng loạt comment (ví dụ khi xoá user).
     * Bài không còn tồn tại thì bỏ qua.
     */
    void decreaseCommentCount(UUID postId, long amount);
}
