package com.socialnetwork.module.relationship.internal.dto.response;

import com.socialnetwork.module.relationship.api.FriendshipStatus;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class FriendshipStatusResponse {

    private UUID userId;

    private FriendshipStatus status;

    private boolean requester;
}