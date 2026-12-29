package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.event.FriendRequestAccepted;
import com.socialnetwork.module.relationship.api.event.FriendRequestSent;
import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.internal.mapper.FriendshipMapper;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.FriendshipService;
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
public class FriendshipServiceImpl implements FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final FriendshipMapper friendshipMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final BlockGuard blockGuard;
    private final UserCardAssembler cards;
    private final GraphCache graphCache;

    // ============================================================
    // FRIEND REQUEST
    // ============================================================

    @Override
    @Transactional
    public FriendshipResponse sendRequest(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(currentUserId, targetUserId, ErrorCode.CANNOT_FRIEND_SELF);
        blockGuard.ensureNotBlocked(currentUserId, targetUserId);

        friendshipRepository.findBetween(currentUserId, targetUserId).ifPresent(existing -> {
            if (existing.getStatus() == FriendshipStatus.ACCEPTED) {
                throw new BusinessException(ErrorCode.ALREADY_FRIENDS);
            }
            if (existing.getStatus() == FriendshipStatus.PENDING) {
                throw new BusinessException(existing.getRequesterId().equals(currentUserId)
                        ? ErrorCode.FRIEND_REQUEST_ALREADY_SENT
                        : ErrorCode.FRIEND_REQUEST_ALREADY_RECEIVED);
            }
        });

        Friendship friendship = Friendship.builder()
                .requesterId(currentUserId)
                .addresseeId(targetUserId)
                .status(FriendshipStatus.PENDING)
                .build();

        FriendshipResponse response = friendshipMapper.toResponse(friendshipRepository.save(friendship));

        eventPublisher.publishEvent(new FriendRequestSent(currentUserId, targetUserId, Instant.now()));
        return response;
    }

    // ============================================================
    // ACCEPT REQUEST
    // ============================================================

    @Override
    @Transactional
    public FriendshipResponse acceptRequest(UUID currentUserId, UUID requesterId) {
        RelationshipValidator.validateNotSelf(currentUserId, requesterId, ErrorCode.CANNOT_FRIEND_SELF);
        blockGuard.ensureNotBlocked(currentUserId, requesterId);

        Friendship friendship = findPending(currentUserId, requesterId, requesterId);
        friendship.setStatus(FriendshipStatus.ACCEPTED);

        FriendshipResponse response = friendshipMapper.toResponse(friendshipRepository.save(friendship));
        graphCache.evict(currentUserId, requesterId);

        eventPublisher.publishEvent(new FriendRequestAccepted(requesterId, currentUserId, Instant.now()));
        return response;
    }

    // ============================================================
    // REJECT / CANCEL / UNFRIEND
    // ============================================================

    @Override
    @Transactional
    public void rejectRequest(UUID currentUserId, UUID requesterId) {
        RelationshipValidator.validateNotSelf(currentUserId, requesterId, ErrorCode.CANNOT_FRIEND_SELF);
        friendshipRepository.delete(findPending(currentUserId, requesterId, requesterId));
    }

    @Override
    @Transactional
    public void cancelRequest(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(currentUserId, targetUserId, ErrorCode.CANNOT_FRIEND_SELF);
        friendshipRepository.delete(findPending(currentUserId, targetUserId, currentUserId));
    }

    @Override
    @Transactional
    public void unfriend(UUID currentUserId, UUID friendId) {
        RelationshipValidator.validateNotSelf(currentUserId, friendId, ErrorCode.CANNOT_FRIEND_SELF);

        Friendship friendship = friendshipRepository.findBetween(currentUserId, friendId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIENDSHIP_NOT_FOUND));

        if (friendship.getStatus() != FriendshipStatus.ACCEPTED) {
            throw new BusinessException(ErrorCode.NOT_FRIENDS);
        }
        friendshipRepository.delete(friendship);
        graphCache.evict(currentUserId, friendId);
    }

    /** Lời mời đang chờ giữa me và other, phải do expectedRequester gửi. */
    private Friendship findPending(UUID me, UUID other, UUID expectedRequester) {
        Friendship f = friendshipRepository.findBetween(me, other)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND));

        UUID expectedAddressee = expectedRequester.equals(me) ? other : me;
        if (!f.getRequesterId().equals(expectedRequester) || !f.getAddresseeId().equals(expectedAddressee)) {
            throw new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
        }
        if (f.getStatus() != FriendshipStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_FRIEND_REQUEST_STATUS);
        }
        return f;
    }

    // ============================================================
    // LISTS (trả thẻ người dùng, gom lô)
    // ============================================================

    @Override
    public Page<UserCardResponse> getFriends(UUID me, Pageable pageable) {
        Page<Friendship> page = friendshipRepository.findAllByUserIdAndStatus(me, FriendshipStatus.ACCEPTED, pageable);
        return toCards(me, page, pageable, f -> other(f, me));
    }

    @Override
    public Page<UserCardResponse> getReceivedRequests(UUID me, Pageable pageable) {
        Page<Friendship> page = friendshipRepository.findByAddresseeIdAndStatus(me, FriendshipStatus.PENDING, pageable);
        return toCards(me, page, pageable, Friendship::getRequesterId);
    }

    @Override
    public Page<UserCardResponse> getSentRequests(UUID me, Pageable pageable) {
        Page<Friendship> page = friendshipRepository.findByRequesterIdAndStatus(me, FriendshipStatus.PENDING, pageable);
        return toCards(me, page, pageable, Friendship::getAddresseeId);
    }

    @Override
    public List<UserCardResponse> getSuggestions(UUID me, int limit) {
        var rows = friendshipRepository.findSuggestions(me, Math.max(1, Math.min(limit, 50)));
        List<UUID> ids = rows.stream().map(FriendshipRepository.MutualRow::getUserId).toList();
        Map<UUID, Long> mutual = rows.stream().collect(Collectors.toMap(
                FriendshipRepository.MutualRow::getUserId, FriendshipRepository.MutualRow::getCnt));
        return cards.build(me, ids, Map.of(), mutual);
    }

    private Page<UserCardResponse> toCards(
            UUID me, Page<Friendship> page, Pageable pageable, Function<Friendship, UUID> pickUser
    ) {
        List<UUID> ids = new ArrayList<>();
        Map<UUID, Instant> since = new HashMap<>();   // HashMap cho phép value null
        for (Friendship f : page.getContent()) {
            UUID id = pickUser.apply(f);
            ids.add(id);
            since.putIfAbsent(id, f.getUpdatedAt());
        }
        return new PageImpl<>(cards.build(me, ids, since), pageable, page.getTotalElements());
    }

    private static UUID other(Friendship f, UUID me) {
        return f.getRequesterId().equals(me) ? f.getAddresseeId() : f.getRequesterId();
    }

    // ============================================================
    // COUNT
    // ============================================================

    @Override
    public long countFriends(UUID userId) {
        return friendshipRepository.countFriends(userId);
    }
}