package com.socialnetwork.module.relationship.api.event;

import java.time.Instant;
import java.util.UUID;

/** accepter vừa chấp nhận lời mời của requester, hai người thành bạn bè. */
public record FriendRequestAccepted(
        UUID requesterId,
        UUID accepterId,
        Instant occurredAt
) {
}
