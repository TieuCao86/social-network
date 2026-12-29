package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.event.UserFollowed;
import com.socialnetwork.module.relationship.internal.dto.response.FollowResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.entity.Follow;
import com.socialnetwork.module.relationship.internal.mapper.FollowMapper;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.service.FollowService;
import com.socialnetwork.module.relationship.internal.util.BlockGuard;
import com.socialnetwork.module.relationship.internal.util.RelationshipValidator;
import com.socialnetwork.module.relationship.internal.util.UserCardAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FollowServiceImpl implements FollowService {

    private final FollowRepository followRepository;
    private final FollowMapper followMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final BlockGuard blockGuard;
    private final UserCardAssembler cards;
    private final GraphCache graphCache;

    // ============================================================
    // FOLLOW / UNFOLLOW
    // ============================================================

    @Override
    @Transactional
    public FollowResponse follow(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(currentUserId, targetUserId, ErrorCode.CANNOT_FOLLOW_SELF);
        blockGuard.ensureNotBlocked(currentUserId, targetUserId);

        if (followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId)) {
            throw new BusinessException(ErrorCode.ALREADY_FOLLOWING);
        }

        Follow follow = Follow.builder()
                .followerId(currentUserId)
                .followingId(targetUserId)
                .build();

        FollowResponse response = followMapper.toResponse(followRepository.save(follow));
        graphCache.evict(currentUserId, targetUserId);

        eventPublisher.publishEvent(new UserFollowed(currentUserId, targetUserId, Instant.now()));
        return response;
    }

    @Override
    @Transactional
    public void unfollow(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(currentUserId, targetUserId, ErrorCode.CANNOT_FOLLOW_SELF);

        Follow follow = followRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOLLOWING));

        followRepository.delete(follow);
        graphCache.evict(currentUserId, targetUserId);
    }

    @Override
    public boolean isFollowing(UUID currentUserId, UUID targetUserId) {
        if (currentUserId.equals(targetUserId)) {
            return false;
        }
        return followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId);
    }

    // ============================================================
    // LISTS (thẻ người dùng, gom lô)
    // ============================================================

    /** Người mình đang theo dõi */
    @Override
    public Page<UserCardResponse> getFollowing(UUID me, Pageable pageable) {
        return toCards(me, followRepository.findByFollowerId(me, pageable), pageable, Follow::getFollowingId);
    }

    /** Người đang theo dõi mình */
    @Override
    public Page<UserCardResponse> getFollowers(UUID me, Pageable pageable) {
        return toCards(me, followRepository.findByFollowingId(me, pageable), pageable, Follow::getFollowerId);
    }

    private Page<UserCardResponse> toCards(
            UUID me, Page<Follow> page, Pageable pageable, Function<Follow, UUID> pickUser
    ) {
        List<UUID> ids = new ArrayList<>();
        Map<UUID, Instant> since = new HashMap<>();   // HashMap cho phép value null
        for (Follow f : page.getContent()) {
            UUID id = pickUser.apply(f);
            ids.add(id);
            since.putIfAbsent(id, f.getCreatedAt());
        }
        return new PageImpl<>(cards.build(me, ids, since), pageable, page.getTotalElements());
    }

    // ============================================================
    // COUNT
    // ============================================================

    @Override
    public long countFollowing(UUID userId) {
        return followRepository.countByFollowerId(userId);
    }

    @Override
    public long countFollowers(UUID userId) {
        return followRepository.countByFollowingId(userId);
    }
}