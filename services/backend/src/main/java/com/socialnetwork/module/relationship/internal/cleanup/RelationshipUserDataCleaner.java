package com.socialnetwork.module.relationship.internal.cleanup;

import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import com.socialnetwork.module.relationship.internal.repository.BlockRepository;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.repository.FriendshipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Xoá bạn bè, lời mời, chặn, follow của user đã xoá. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RelationshipUserDataCleaner {

    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final GraphCache graphCache;

    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purge(UUID userId) {
        int friendships = friendshipRepository.deleteAllInvolving(userId);
        int follows = followRepository.deleteAllInvolving(userId);

        blockRepository.deleteAllByUser(userId);
        graphCache.clear();

        log.info("[relationship] Đã xoá {} friendship, {} follow của user {}",
                friendships, follows, userId);
    }
}
