package com.socialnetwork.module.post.internal.cleanup;

import com.socialnetwork.module.post.api.event.PostsPurged;
import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.internal.repository.PostMediaRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Dọn dữ liệu post của user đã xoá:
 * 1. Reaction của user trên bài người khác: trừ bộ đếm rồi xoá (trước đây CASCADE xoá
 *    nhưng KHÔNG trừ bộ đếm, nên số reaction bị lệch).
 * 2. Bài viết của user: xoá vĩnh viễn cùng media, reaction, bộ đếm theo loại;
 *    phát PostsPurged để module comment xoá comment của các bài này.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostUserDataCleaner {

    private final PostRepository postRepository;
    private final PostMediaRepository postMediaRepository;
    private final PostReactionRepository postReactionRepository;
    private final PostReactionCountRepository postReactionCountRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purge(UUID userId) {
        // 1. Reaction của user
        List<PostReaction> reactions = postReactionRepository.findAllByUser(userId);
        for (PostReaction reaction : reactions) {
            postReactionCountRepository.decrement(reaction.getPostId(), reaction.getType());
            postRepository.decrementReactionCount(reaction.getPostId());
        }
        postReactionRepository.deleteAllByUser(userId);
        postReactionRepository.deleteMediaReactionsByUser(userId);

        // 2. Bài viết của user
        List<UUID> postIds = postRepository.findIdsByAuthorId(userId);
        if (!postIds.isEmpty()) {
            postReactionRepository.deleteAllByPostIdIn(postIds);
            postReactionCountRepository.deleteAllByPostIdIn(postIds);
            // media_reactions của các media này: FK nội bộ ON DELETE CASCADE trong DB
            postMediaRepository.deleteAllByPostIdIn(postIds);
            postRepository.deleteAllByIdIn(postIds);

            eventPublisher.publishEvent(new PostsPurged(userId, postIds, Instant.now()));
        }

        log.info("[post] Đã xoá {} reaction, {} bài viết của user {}",
                reactions.size(), postIds.size(), userId);
    }
}
