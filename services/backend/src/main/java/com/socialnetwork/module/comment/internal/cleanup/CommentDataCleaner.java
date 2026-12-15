package com.socialnetwork.module.comment.internal.cleanup;

import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import com.socialnetwork.module.comment.internal.repository.CommentMediaRepository;
import com.socialnetwork.module.comment.internal.repository.CommentRepository;
import com.socialnetwork.module.post.api.PostCounterApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Xoá comment hàng loạt (khi xoá user, hoặc khi bài viết bị xoá vĩnh viễn).
 * Xoá luôn mọi reply bên dưới (mọi cấp) và media của chúng.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentDataCleaner {

    private final CommentRepository commentRepository;
    private final CommentMediaRepository commentMediaRepository;
    private final PostCounterApi postCounterApi;

    /**
     * Comment của user (và reply của người khác bên dưới).
     * Trừ comment_count của từng bài đúng bằng số comment ACTIVE bị xoá
     * (trừ nguyên tử, không ghi đè, để không mất lượt tăng của comment mới tạo cùng lúc).
     */
    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purgeByUser(UUID userId) {
        List<UUID> rootIds = commentRepository.findIdsByUserId(userId);
        if (rootIds.isEmpty()) {
            return;
        }

        Set<UUID> allIds = withDescendants(rootIds);

        // Đếm TRƯỚC khi xoá: comment đã xoá mềm (DELETED) vốn không nằm trong comment_count
        List<CommentRepository.PostCountView> activePerPost =
                commentRepository.countByPostAmongIds(allIds, CommentStatus.ACTIVE);

        deleteAll(allIds);

        for (CommentRepository.PostCountView row : activePerPost) {
            postCounterApi.decreaseCommentCount(row.getPostId(), row.getTotal());
        }

        log.info("[comment] Đã xoá {} comment của user {} trên {} bài viết",
                allIds.size(), userId, activePerPost.size());
    }

    /** Comment của các bài đã bị xoá vĩnh viễn (bài không còn nên không cần sửa bộ đếm). */
    @Transactional // tham gia transaction mới mà @ApplicationModuleListener đã mở
    public void purgeByPosts(Collection<UUID> postIds) {
        if (postIds.isEmpty()) {
            return;
        }

        List<UUID> ids = commentRepository.findIdsByPostIdIn(postIds);
        if (ids.isEmpty()) {
            return;
        }

        deleteAll(ids);

        log.info("[comment] Đã xoá {} comment của {} bài viết bị xoá", ids.size(), postIds.size());
    }

    /** Thêm mọi reply (mọi cấp) bên dưới các comment gốc. */
    private Set<UUID> withDescendants(List<UUID> rootIds) {
        Set<UUID> all = new LinkedHashSet<>(rootIds);
        List<UUID> frontier = new ArrayList<>(rootIds);

        while (!frontier.isEmpty()) {
            List<UUID> children = commentRepository.findIdsByParentIdIn(frontier).stream()
                    .filter(all::add) // bỏ id đã có, tránh lặp vô hạn
                    .toList();
            frontier = children;
        }
        return all;
    }

    private void deleteAll(Collection<UUID> commentIds) {
        commentMediaRepository.deleteAllByCommentIdIn(commentIds);
        commentRepository.deleteAllByIdIn(commentIds);
    }
}
