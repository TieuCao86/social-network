package com.socialnetwork.module.notification.internal.service.impl;

import com.socialnetwork.module.notification.internal.entity.NotificationType;

/** Câu thông báo (dùng cho cột content và nội dung push) */
final class NotificationText {

    private NotificationText() {
    }

    static String of(NotificationType type, String actor, int count) {
        String who = count > 1 ? actor + " và " + (count - 1) + " người khác" : actor;
        return switch (type) {
            case FRIEND_REQUEST -> who + " đã gửi cho bạn lời mời kết bạn.";
            case FRIEND_ACCEPTED -> who + " đã chấp nhận lời mời kết bạn của bạn.";
            case NEW_FOLLOWER -> who + " đã bắt đầu theo dõi bạn.";
            case POST_REACTION -> who + " đã bày tỏ cảm xúc về bài viết của bạn.";
            case POST_COMMENT -> who + " đã bình luận về bài viết của bạn.";
            case COMMENT_REPLY -> who + " đã trả lời bình luận của bạn.";
            case FRIEND_POST -> who + " vừa đăng một bài viết mới.";
            case NEW_MESSAGE -> who + " đã gửi cho bạn một tin nhắn.";
            case MENTION -> who + " đã nhắc đến bạn.";
            case POST_SHARED -> who + " đã chia sẻ bài viết của bạn.";
        };
    }
}