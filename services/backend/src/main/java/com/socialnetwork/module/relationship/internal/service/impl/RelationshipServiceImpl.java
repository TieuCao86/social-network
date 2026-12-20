package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.internal.dto.response.RelationshipResponse;
import com.socialnetwork.module.relationship.internal.entity.Follow;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import com.socialnetwork.module.relationship.internal.mapper.RelationshipMapper;
import com.socialnetwork.module.relationship.internal.repository.BlockRepository;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.RelationshipService;
import com.socialnetwork.module.relationship.internal.util.RelationshipValidator;
import com.socialnetwork.module.relationship.internal.util.UserCardAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RelationshipServiceImpl implements RelationshipService {

    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final UserCardAssembler cards;

    private final RelationshipMapper relationshipMapper;

    @Override
    public RelationshipResponse getRelationship(UUID me, UUID target) {
        RelationshipValidator.validateNotSelf(me, target, ErrorCode.CANNOT_VIEW_OWN_RELATIONSHIP);

        boolean blocking = blockRepository.existsByBlockerIdAndBlockedId(me, target);
        boolean blockedBy = blockRepository.existsByBlockerIdAndBlockedId(target, me);
        boolean blocked = blocking || blockedBy;

        Friendship f = blocked ? null : friendshipRepository.findBetween(me, target).orElse(null);
        boolean pending = f != null && f.getStatus() == FriendshipStatus.PENDING;
        boolean iRequested = f != null && f.getRequesterId().equals(me);

        return RelationshipResponse.builder()
                .userId(target)
                .relationshipStatus(getStatus(me, target))
                .friend(f != null && f.getStatus() == FriendshipStatus.ACCEPTED)
                .requestSent(pending && iRequested)
                .requestReceived(pending && !iRequested)
                .following(!blocked && followRepository.existsByFollowerIdAndFollowingId(me, target))
                .followedBy(!blocked && followRepository.existsByFollowerIdAndFollowingId(target, me))
                .blocking(blocking)
                .blockedBy(blockedBy)
                .mutualFriendCount(blocked ? 0 : cards.mutualCounts(me, List.of(target)).getOrDefault(target, 0L))
                .build();
    }

    @Override
    public RelationshipStatus getStatus(
            UUID currentUserId,
            UUID targetUserId
    ) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                targetUserId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        if (blockRepository.existsByBlockerIdAndBlockedId(currentUserId, targetUserId)) {
            return RelationshipStatus.BLOCKING;
        }
        if (blockRepository.existsByBlockerIdAndBlockedId(targetUserId, currentUserId)) {
            return RelationshipStatus.BLOCKED_BY;
        }

        Friendship friendship =
                friendshipRepository
                        .findBetween(currentUserId, targetUserId)
                        .orElse(null);

        // ============================================================
        // FRIENDSHIP
        // ============================================================

        if (friendship != null) {

            switch (friendship.getStatus()) {

                case ACCEPTED:
                    return RelationshipStatus.FRIENDS;

                case BLOCKED:
                    if (friendship.getRequesterId().equals(currentUserId)) {
                        return RelationshipStatus.BLOCKING;
                    }

                    return RelationshipStatus.BLOCKED_BY;

                case PENDING:
                    if (friendship.getRequesterId().equals(currentUserId)) {
                        return RelationshipStatus.REQUEST_SENT;
                    }

                    return RelationshipStatus.REQUEST_RECEIVED;
            }
        }

        // ============================================================
        // FOLLOW
        // ============================================================

        boolean currentUserFollowing =
                followRepository.existsByFollowerIdAndFollowingId(
                        currentUserId,
                        targetUserId
                );

        boolean targetUserFollowing =
                followRepository.existsByFollowerIdAndFollowingId(
                        targetUserId,
                        currentUserId
                );

        if (currentUserFollowing && targetUserFollowing) {
            return RelationshipStatus.FOLLOWING_EACH_OTHER;
        }

        if (currentUserFollowing) {
            return RelationshipStatus.FOLLOWING;
        }

        if (targetUserFollowing) {
            return RelationshipStatus.FOLLOWED_BY;
        }

        return RelationshipStatus.NONE;
    }

}