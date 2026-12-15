package com.socialnetwork.module.relationship.internal.dto.response;

import com.socialnetwork.module.relationship.api.FriendshipStatus;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FriendshipResponse {

    private UUID friendshipId;

    private UUID requesterId;

    private UUID addresseeId;

    private FriendshipStatus status;

    private Instant createdAt;

    private Instant updatedAt;
}