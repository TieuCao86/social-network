package com.socialnetwork.module.comment.internal.listener;

import com.socialnetwork.module.comment.api.event.CommentCreated;
import com.socialnetwork.module.comment.api.event.CommentDeleted;
import com.socialnetwork.module.post.api.PostCounterApi;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Cập nhật posts.comment_count qua event.
 *
 * <p>Luồng: CommentServiceImpl lưu comment + publish CommentCreated trong cùng transaction
 * (Modulith ghi 1 dòng vào event_publication). Sau commit, listener này chạy ở transaction
 * mới, gọi PostCounterApi, rồi Modulith đánh dấu dòng event_publication là hoàn tất.
 * Lỗi giữa chừng: dòng đó chưa hoàn tất và được gửi lại khi khởi động lại.
 *
 * <p>Listener nằm trong module comment (không phải post) vì comment đã phụ thuộc post;
 * nếu post nghe event của comment sẽ thành phụ thuộc vòng.
 */
@Component
@RequiredArgsConstructor
public class CommentCountListener {

    private final PostCounterApi postCounterApi;

    @ApplicationModuleListener
    public void on(CommentCreated event) {
        postCounterApi.incrementCommentCount(event.postId());
    }

    @ApplicationModuleListener
    public void on(CommentDeleted event) {
        postCounterApi.decrementCommentCount(event.postId());
    }
}
