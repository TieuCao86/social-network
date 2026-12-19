package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import com.socialnetwork.module.relationship.api.SocialStats;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.RelationshipService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GraphQueryApiImpl implements GraphQueryApi {

    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final RelationshipService relationshipService;

    @Override
    public Optional<FriendshipStatus> findFriendshipStatus(UUID userA, UUID userB) {
        if (userA == null || userB == null || userA.equals(userB)) {
            return Optional.empty();
        }
        return friendshipRepository.findBetween(userA, userB)
                .map(Friendship::getStatus);
    }

    @Override
    public List<UUID> findFriendIds(UUID userId) {
        return friendshipRepository.findFriendIdsByUserIdAndStatus(
                userId,
                FriendshipStatus.ACCEPTED
        );
    }

    @Override
    public RelationshipStatus getRelationshipStatus(UUID currentUserId, UUID targetUserId) {
        return relationshipService.getStatus(currentUserId, targetUserId);
    }

    @Override
    public SocialStats getSocialStats(UUID userId) {
        return new SocialStats(
                friendshipRepository.countFriends(userId),
                followRepository.countByFollowingId(userId),
                followRepository.countByFollowerId(userId)
        );
    }

    @Override
    public List<UUID> findFollowingIds(UUID userId) {
        return followRepository.findFollowingIds(userId);
    }

    @Override
    public Set<UUID> findBlockedUserIds(UUID userId) {
        // Cùng query với RelationshipStatusLookupImpl.blockedUserIds:
        // người mình chặn + người chặn mình (quan hệ BLOCKED, cả hai chiều)
        return new HashSet<>(friendshipRepository.findFriendIdsByUserIdAndStatus(
                userId,
                FriendshipStatus.BLOCKED
        ));
    }
}
