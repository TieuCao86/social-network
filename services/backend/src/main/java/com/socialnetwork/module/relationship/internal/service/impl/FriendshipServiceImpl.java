package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.internal.dto.response.BlockedUserResponse;
import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.internal.mapper.FriendshipMapper;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.FriendshipService;
import com.socialnetwork.module.relationship.internal.util.RelationshipValidator;
import com.socialnetwork.module.relationship.api.event.FriendRequestAccepted;
import com.socialnetwork.module.relationship.api.event.FriendRequestSent;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FriendshipServiceImpl implements FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserQueryApi userQueryApi;
    private final ApplicationEventPublisher eventPublisher;

    private final FriendshipMapper friendshipMapper;

    // ============================================================
    // FRIEND REQUEST
    // ============================================================

    @Override
    @Transactional
    public FriendshipResponse sendRequest(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                targetUserId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        var existing = friendshipRepository.findBetween(currentUserId, targetUserId);

        if (existing.isPresent()) {
            Friendship friendship = existing.get();

            switch (friendship.getStatus()) {
                case ACCEPTED -> throw new BusinessException(ErrorCode.ALREADY_FRIENDS);

                case BLOCKED -> {
                    if (friendship.getRequesterId().equals(currentUserId)) {
                        throw new BusinessException(ErrorCode.BLOCKING_USER);
                    }
                    throw new BusinessException(ErrorCode.BLOCKED_BY_USER);
                }

                case PENDING -> {
                    if (friendship.getRequesterId().equals(currentUserId)) {
                        throw new BusinessException(ErrorCode.FRIEND_REQUEST_ALREADY_SENT);
                    }
                    throw new BusinessException(ErrorCode.FRIEND_REQUEST_ALREADY_RECEIVED);
                }
            }
        }

        Friendship friendship = Friendship.builder()
                .requesterId(currentUserId)
                .addresseeId(targetUserId)
                .status(FriendshipStatus.PENDING)
                .build();

        FriendshipResponse response =
                friendshipMapper.toResponse(friendshipRepository.save(friendship));

        eventPublisher.publishEvent(
                new FriendRequestSent(currentUserId, targetUserId, Instant.now())
        );

        return response;
    }

    // ============================================================
    // ACCEPT REQUEST
    // ============================================================

    @Override
    @Transactional
    public FriendshipResponse acceptRequest(UUID currentUserId, UUID requesterId) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                requesterId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        Friendship friendship = friendshipRepository.findBetween(currentUserId, requesterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND));

        if (!friendship.getRequesterId().equals(requesterId) || !friendship.getAddresseeId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
        }

        if (friendship.getStatus() != FriendshipStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_FRIEND_REQUEST_STATUS);
        }

        friendship.setStatus(FriendshipStatus.ACCEPTED);

        FriendshipResponse response =
                friendshipMapper.toResponse(friendshipRepository.save(friendship));

        eventPublisher.publishEvent(
                new FriendRequestAccepted(requesterId, currentUserId, Instant.now())
        );

        return response;
    }

    // ============================================================
    // REJECT REQUEST
    // ============================================================

    @Override
    @Transactional
    public void rejectRequest(UUID currentUserId, UUID requesterId) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                requesterId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        Friendship friendship = friendshipRepository.findBetween(currentUserId, requesterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND));

        if (!friendship.getRequesterId().equals(requesterId) || !friendship.getAddresseeId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
        }

        if (friendship.getStatus() != FriendshipStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_FRIEND_REQUEST_STATUS);
        }

        friendshipRepository.delete(friendship);
    }

    // ============================================================
    // CANCEL REQUEST
    // ============================================================

    @Override
    @Transactional
    public void cancelRequest(UUID currentUserId, UUID targetUserId) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                targetUserId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        Friendship friendship = friendshipRepository.findBetween(currentUserId, targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND));

        if (!friendship.getRequesterId().equals(currentUserId) || !friendship.getAddresseeId().equals(targetUserId)) {
            throw new BusinessException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
        }

        if (friendship.getStatus() != FriendshipStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_FRIEND_REQUEST_STATUS);
        }

        friendshipRepository.delete(friendship);
    }

    // ============================================================
    // UNFRIEND
    // ============================================================

    @Override
    @Transactional
    public void unfriend(UUID currentUserId, UUID friendId) {
        RelationshipValidator.validateNotSelf(
                currentUserId,
                friendId,
                ErrorCode.CANNOT_FRIEND_SELF
        );

        Friendship friendship = friendshipRepository.findBetween(currentUserId, friendId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIENDSHIP_NOT_FOUND));

        if (friendship.getStatus() != FriendshipStatus.ACCEPTED) {
            throw new BusinessException(ErrorCode.NOT_FRIENDS);
        }

        friendshipRepository.delete(friendship);
    }

    // ============================================================
    // FRIEND LIST
    // ============================================================

    @Override
    public Page<FriendshipResponse> getFriends(UUID currentUserId, Pageable pageable) {
        return friendshipRepository.findAllByUserIdAndStatus(
                currentUserId,
                FriendshipStatus.ACCEPTED,
                pageable
        ).map(friendshipMapper::toResponse);
    }

    // ============================================================
    // RECEIVED REQUESTS
    // ============================================================

    @Override
    public Page<FriendshipResponse> getReceivedRequests(UUID currentUserId, Pageable pageable) {
        return friendshipRepository.findByAddresseeIdAndStatus(
                currentUserId,
                FriendshipStatus.PENDING,
                pageable
        ).map(friendshipMapper::toResponse);
    }

    // ============================================================
    // SENT REQUESTS
    // ============================================================

    @Override
    public Page<FriendshipResponse> getSentRequests(UUID currentUserId, Pageable pageable) {
        return friendshipRepository.findByRequesterIdAndStatus(
                currentUserId,
                FriendshipStatus.PENDING,
                pageable
        ).map(friendshipMapper::toResponse);
    }

    @Override
    public Page<BlockedUserResponse> getBlockedUsers(
            UUID currentUserId,
            Pageable pageable
    ) {
        Page<Friendship> page = friendshipRepository
                .findAllByUserIdAndStatus(
                        currentUserId,
                        FriendshipStatus.BLOCKED,
                        pageable
                );

        List<UUID> blockedUserIds = page.getContent().stream()
                .map(friendship -> otherUserId(friendship, currentUserId))
                .toList();

        // 1 lần gọi cho cả trang thay vì 1 query mỗi dòng
        Map<UUID, UserSummary> users = userQueryApi.findSummaries(blockedUserIds);

        return page.map(friendship -> {
            UUID blockedUserId = otherUserId(friendship, currentUserId);

            UserSummary blockedUser = users.get(blockedUserId);
            if (blockedUser == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }

            return BlockedUserResponse.builder()
                    .userId(blockedUser.userId())
                    .username(blockedUser.username())
                    .build();
        });
    }

    private static UUID otherUserId(Friendship friendship, UUID currentUserId) {
        return friendship.getRequesterId().equals(currentUserId)
                ? friendship.getAddresseeId()
                : friendship.getRequesterId();
    }

    // ============================================================
    // COUNT FRIENDS
    // ============================================================

    @Override
    public long countFriends(UUID userId) {
        return friendshipRepository.countFriends(userId);
    }
}