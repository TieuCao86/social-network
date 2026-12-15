package com.socialnetwork.module.comment.internal.cleanup;

import com.socialnetwork.module.post.api.event.PostsPurged;
import com.socialnetwork.module.user.api.event.UserDeleted;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Dọn comment thay cho ON DELETE CASCADE:
 * - UserDeleted : xoá comment của user (kèm reply bên dưới).
 * - PostsPurged : xoá comment của các bài bị xoá vĩnh viễn.
 *
 * <p>@ApplicationModuleListener: chạy sau commit, bất đồng bộ, transaction mới,
 * có event_publication đảm bảo gửi lại nếu lỗi.
 */
@Component
@RequiredArgsConstructor
public class CommentUserDeletedListener {

    private final CommentDataCleaner cleaner;

    @ApplicationModuleListener
    public void onUserDeleted(UserDeleted event) {
        cleaner.purgeByUser(event.userId());
    }

    @ApplicationModuleListener
    public void onPostsPurged(PostsPurged event) {
        cleaner.purgeByPosts(event.postIds());
    }
}
