package com.socialnetwork.module.notification.internal.entity;

public enum NotificationType {
    FRIEND_REQUEST,   // referenceId = người gửi lời mời
    FRIEND_ACCEPTED,  // referenceId = người chấp nhận
    NEW_FOLLOWER,     // referenceId = người theo dõi
    POST_REACTION,    // referenceId = bài viết (gom)
    POST_COMMENT,     // referenceId = bài viết (gom)
    COMMENT_REPLY,    // referenceId = bài viết
    FRIEND_POST,
    NEW_MESSAGE,
    MENTION,          // referenceId = bài viết có nhắc tới mình
    POST_SHARED;      // referenceId = bài chia sẻ mới

    /** Nhóm trong Cài đặt → Thông báo (null: không tắt được) */
    public com.socialnetwork.module.user.api.NotificationCategory category() {
        return switch (this) {
            case POST_REACTION -> com.socialnetwork.module.user.api.NotificationCategory.REACTIONS;
            case POST_COMMENT, COMMENT_REPLY -> com.socialnetwork.module.user.api.NotificationCategory.COMMENTS;
            case FRIEND_REQUEST, FRIEND_ACCEPTED -> com.socialnetwork.module.user.api.NotificationCategory.FRIEND_REQUESTS;
            case NEW_FOLLOWER -> com.socialnetwork.module.user.api.NotificationCategory.FOLLOWERS;
            case MENTION -> com.socialnetwork.module.user.api.NotificationCategory.MENTIONS;
            case POST_SHARED -> com.socialnetwork.module.user.api.NotificationCategory.SHARES;
            case FRIEND_POST, NEW_MESSAGE -> null;
        };
    }

    /** Nhiều người cùng tác động lên 1 bài thì gom thành 1 thông báo */
    public boolean groupable() {
        return this == POST_REACTION || this == POST_COMMENT;
    }

    /** Bấm vào thông báo thì mở trang cá nhân (true) hay bài viết (false) */
    public boolean targetsProfile() {
        return this == FRIEND_REQUEST || this == FRIEND_ACCEPTED || this == NEW_FOLLOWER;
    }
}