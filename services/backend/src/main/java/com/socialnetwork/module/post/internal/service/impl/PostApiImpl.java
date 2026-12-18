package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.module.post.api.PostCounterApi;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.post.api.PostRef;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PostApiImpl implements PostQueryApi, PostCounterApi {

    private final PostAccessPolicy postAccessPolicy;
    private final PostRepository postRepository;

    @Override
    @Transactional(readOnly = true)
    public PostRef requireViewablePost(UUID viewerId, UUID postId) {
        Post post = postAccessPolicy.requireViewablePost(viewerId, postId);
        return new PostRef(post.getId(), post.getAuthorId());
    }

    // MANDATORY: luôn chạy trong transaction của listener, để việc tăng bộ đếm và việc
    // đánh dấu event hoàn tất trong event_publication cùng commit hoặc cùng rollback.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void incrementCommentCount(UUID postId) {
        // Điều kiện status = ACTIVE nằm trong câu UPDATE: kiểm tra và tăng là một bước.
        // 0 dòng = bài đã bị xoá: không cần đếm nữa.
        postRepository.incrementCommentCount(postId, PostStatus.ACTIVE);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void decrementCommentCount(UUID postId) {
        postRepository.decrementCommentCount(postId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void decreaseCommentCount(UUID postId, long amount) {
        if (amount > 0) {
            postRepository.decreaseCommentCount(postId, amount);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countVisiblePosts(UUID viewerId, UUID authorId) {
        Set<PostVisibility> levels = postAccessPolicy.visibleLevels(viewerId, authorId);
        if (levels.isEmpty()) {
            return 0;   // bị chặn: khỏi hỏi DB, và tránh IN () rỗng
        }
        return postRepository.countByAuthorIdAndStatusAndVisibilityIn(
                authorId, PostStatus.ACTIVE, levels);
    }
}
