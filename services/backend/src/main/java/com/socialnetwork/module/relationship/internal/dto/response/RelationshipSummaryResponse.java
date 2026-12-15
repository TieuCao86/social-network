package com.socialnetwork.module.relationship.internal.dto.response;

import com.socialnetwork.module.relationship.api.RelationshipStatus;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class RelationshipSummaryResponse {
    private UUID userId;
    private RelationshipStatus relationshipStatus;
}