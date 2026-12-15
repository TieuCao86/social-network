package com.socialnetwork.module.relationship.internal.service;

import com.socialnetwork.module.relationship.internal.dto.response.RelationshipResponse;
import com.socialnetwork.module.relationship.api.RelationshipStatus;

import java.util.UUID;

public interface RelationshipService {

    RelationshipResponse getRelationship(
            UUID currentUserId,
            UUID targetUserId
    );

    RelationshipStatus getStatus(
            UUID currentUserId,
            UUID targetUserId
    );
}