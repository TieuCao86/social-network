package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.RelationshipService;
import com.socialnetwork.module.user.api.RelationshipStatusLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Cài đặt SPI của module user: cho user biết quan hệ giữa hai người khi tìm kiếm. */
@Component
@RequiredArgsConstructor
public class RelationshipStatusLookupImpl implements RelationshipStatusLookup {

    private final RelationshipService relationshipService;
    private final FriendshipRepository friendshipRepository;

    @Override
    public String statusBetween(UUID currentUserId, UUID targetUserId) {
        return relationshipService.getStatus(currentUserId, targetUserId).name();
    }

    @Override
    public Set<UUID> blockedUserIds(UUID userId) {
        return new HashSet<>(friendshipRepository.findFriendIdsByUserIdAndStatus(
                userId,
                FriendshipStatus.BLOCKED
        ));
    }
}
