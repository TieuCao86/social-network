package com.socialnetwork.module.relationship.api.event;

import java.time.Instant;
import java.util.UUID;

/** follower vừa follow following. */
public record UserFollowed(
        UUID followerId,
        UUID followingId,
        Instant occurredAt
) {
}
