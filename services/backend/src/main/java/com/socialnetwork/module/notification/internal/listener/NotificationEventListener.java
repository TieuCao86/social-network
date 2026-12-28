package com.socialnetwork.module.notification.internal.listener;

import com.socialnetwork.common.event.UsersMentioned;
import com.socialnetwork.module.comment.api.event.CommentCreated;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.post.api.event.PostShared;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.module.notification.internal.service.NotificationService;
import com.socialnetwork.module.post.api.event.ReactionToggled;
import com.socialnetwork.module.relationship.api.event.FriendRequestAccepted;
import com.socialnetwork.module.relationship.api.event.FriendRequestSent;
import com.socialnetwork.module.relationship.api.event.UserBlocked;
import com.socialnetwork.module.relationship.api.event.UserFollowed;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

import static com.socialnetwork.module.notification.internal.entity.NotificationType.*;

/**
 * Mỗi hàm chạy SAU khi transaction phát event commit, ở thread riêng, transaction mới.
 * Lỗi thì event được giữ ở event_publication và gửi lại khi app khởi động lại.
 */
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notifications;
    private final UserAccountStateApi accountState;
    private final PostQueryApi postQueryApi;

    @ApplicationModuleListener
    public void on(FriendRequestSent e) {
        notifications.notify(e.addresseeId(), e.requesterId(), FRIEND_REQUEST, e.requesterId());
    }

    @ApplicationModuleListener
    public void on(FriendRequestAccepted e) {
        notifications.notify(e.requesterId(), e.accepterId(), FRIEND_ACCEPTED, e.accepterId());
    }

    @ApplicationModuleListener
    public void on(UserFollowed e) {
        notifications.notify(e.followingId(), e.followerId(), NEW_FOLLOWER, e.followerId());
    }

    @ApplicationModuleListener
    public void on(ReactionToggled e) {
        // Chỉ lần đầu thả; đổi loại hay gỡ thì không báo
        if (e.isAdded()) {
            notifications.notify(e.postAuthorId(), e.userId(), POST_REACTION, e.postId());
        }
    }

    @ApplicationModuleListener
    public void on(CommentCreated e) {
        if (e.isReply() && e.parentAuthorId() != null) {
            notifications.notify(e.parentAuthorId(), e.authorId(), COMMENT_REPLY, e.postId());
        }
        // Chủ bài vừa là người được trả lời thì chỉ nhận 1 thông báo (COMMENT_REPLY)
        if (!e.isReply() || !Objects.equals(e.postAuthorId(), e.parentAuthorId())) {
            notifications.notify(e.postAuthorId(), e.authorId(), POST_COMMENT, e.postId());
        }
    }

    @ApplicationModuleListener
    public void on(PostShared e) {
        notifications.notify(e.originalAuthorId(), e.sharerId(), POST_SHARED, e.sharePostId());
    }

    /** Chỉ báo cho người xem được bài đó (bài "Bạn bè" nhắc tên người lạ thì người lạ không nhận) */
    @ApplicationModuleListener
    public void on(UsersMentioned e) {
        for (UUID userId : accountState.findIdsByUsernames(e.usernames()).values()) {
            if (userId.equals(e.actorId())) continue;
            if (!accountState.findPrivacy(userId).allowTagging()) continue;
            try {
                postQueryApi.requireViewablePost(userId, e.postId());
            } catch (RuntimeException notVisible) {
                continue;
            }
            notifications.notify(userId, e.actorId(), MENTION, e.postId());
        }
    }

    @ApplicationModuleListener
    public void on(UserBlocked e) {
        notifications.removeBetween(e.blockerId(), e.blockedId());
    }
}