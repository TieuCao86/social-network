package com.socialnetwork.module.notification.internal.entity;

public enum NotificationType {
    FRIEND_REQUEST,   // referenceId = người gửi lời mời
    FRIEND_ACCEPTED,  // referenceId = người chấp nhận
    NEW_FOLLOWER,     // referenceId = người theo dõi
    POST_REACTION,    // referenceId = bài viết (gom)
    POST_COMMENT,     // referenceId = bài viết (gom)
    COMMENT_REPLY,    // referenceId = bài viết
    FRIEND_POST,
    NEW_MESSAGE;

    /** Nhiều người cùng tác động lên 1 bài thì gom thành 1 thông báo */
    public boolean groupable() {
        return this == POST_REACTION || this == POST_COMMENT;
    }

    /** Bấm vào thông báo thì mở trang cá nhân (true) hay bài viết (false) */
    public boolean targetsProfile() {
        return this == FRIEND_REQUEST || this == FRIEND_ACCEPTED || this == NEW_FOLLOWER;
    }
}