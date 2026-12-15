package com.socialnetwork.module.relationship.api.event;

import java.time.Instant;
import java.util.UUID;

/** requester vừa gửi lời mời kết bạn tới addressee. */
public record FriendRequestSent(
        UUID requesterId,
        UUID addresseeId,
        Instant occurredAt
) {
}
