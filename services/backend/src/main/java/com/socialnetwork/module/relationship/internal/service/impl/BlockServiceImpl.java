package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.event.UserBlocked;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.entity.Block;
import com.socialnetwork.module.relationship.internal.repository.BlockRepository;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import com.socialnetwork.module.relationship.internal.service.BlockService;
import com.socialnetwork.module.relationship.internal.util.RelationshipValidator;
import com.socialnetwork.module.relationship.internal.util.UserCardAssembler;
import com.socialnetwork.module.user.api.UserQueryApi;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BlockServiceImpl implements BlockService {

    private final BlockRepository blockRepository;
    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final UserQueryApi userQueryApi;
    private final UserCardAssembler cards;
    private final ApplicationEventPublisher eventPublisher;
    private final GraphCache graphCache;

    /** Chặn = xoá bạn bè/lời mời + follow hai chiều, rồi ghi bảng blocks. Gọi lại nhiều lần vẫn an toàn. */
    @Override
    @Transactional
    public void block(UUID me, UUID target) {
        RelationshipValidator.validateNotSelf(me, target, ErrorCode.CANNOT_BLOCK_SELF);

        if (userQueryApi.findSummaries(List.of(target)).isEmpty()) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (blockRepository.existsByBlockerIdAndBlockedId(me, target)) {
            return;
        }

        friendshipRepository.deleteBetween(me, target);
        followRepository.deleteBetween(me, target);

        Instant now = Instant.now();
        blockRepository.save(Block.builder().blockerId(me).blockedId(target).createdAt(now).build());
        graphCache.evict(me, target);

        eventPublisher.publishEvent(new UserBlocked(me, target, now));
    }

    /** Bỏ chặn không khôi phục bạn bè/follow cũ (giống Facebook). */
    @Override
    @Transactional
    public void unblock(UUID me, UUID target) {
        blockRepository.deletePair(me, target);
        graphCache.evict(me, target);
    }

    @Override
    public Page<UserCardResponse> getBlockedUsers(UUID me, Pageable pageable) {
        Page<Block> page = blockRepository.findByBlockerIdOrderByCreatedAtDesc(me, pageable);

        List<UUID> ids = page.getContent().stream().map(Block::getBlockedId).toList();
        Map<UUID, Instant> since = page.getContent().stream()
                .collect(Collectors.toMap(Block::getBlockedId, Block::getCreatedAt));

        // Người bị chặn: không tính bạn chung
        return new PageImpl<>(cards.build(me, ids, since, Map.of()), pageable, page.getTotalElements());
    }
}