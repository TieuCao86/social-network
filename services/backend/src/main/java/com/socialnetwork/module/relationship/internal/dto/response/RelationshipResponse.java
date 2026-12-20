package com.socialnetwork.module.relationship.internal.dto.response;

import com.socialnetwork.module.relationship.api.RelationshipStatus;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class RelationshipResponse {
    private UUID userId;
    /** Trạng thái chính để chọn nút hiển thị */
    private RelationshipStatus relationshipStatus;

    private boolean friend;
    private boolean requestSent;
    private boolean requestReceived;
    private boolean following;
    private boolean followedBy;
    private boolean blocking;
    private boolean blockedBy;

    private long mutualFriendCount;
}