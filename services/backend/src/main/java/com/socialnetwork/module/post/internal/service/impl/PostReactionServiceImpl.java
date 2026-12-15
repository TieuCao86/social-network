package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.util.FileUrls;
import com.socialnetwork.module.post.internal.dto.response.ReactionResponse;
import com.socialnetwork.module.post.internal.dto.response.ReactionUserResponse;
import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.internal.entity.PostReactionCount;
import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.post.internal.service.PostReactionService;
import com.socialnetwork.module.post.api.event.ReactionToggled;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PostReactionServiceImpl implements PostReactionService {

    private static final int MAX_ATTEMPTS = 3;

    private final PostRepository postRepository;
    private final PostReactionRepository postReactionRepository;
    private final PostReactionCountRepository postReactionCountRepository;
    private final UserQueryApi userQueryApi;
    private final ApplicationEventPublisher eventPublisher;
    private final PostAccessPolicy postAccessPolicy;

    @Override
    @Transactional
    public ReactionResponse toggleReaction(UUID postId, UUID currentUserId, ReactionType type) {

        // 1. Bài phải tồn tại, ACTIVE và người dùng được phép xem (nếu không: 404).
        //    Chỉ đọc, KHÔNG khóa dòng.
        Post post = postAccessPolicy.requireViewablePost(currentUserId, postId);

        ReactionType targetType = (type != null) ? type : ReactionType.LIKE;

        // 2. Mỗi lần thử: đọc trạng thái hiện tại rồi chạy MỘT câu lệnh có điều kiện.
        //    Chỉ khi câu lệnh thật sự đổi dòng (== 1) mới đổi bộ đếm. rows == 0 nghĩa là
        //    request song song của cùng user vừa đổi trạng thái -> đọc lại và thử tiếp.
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {

            ReactionType current = postReactionRepository
                    .findByPostIdAndUserId(postId, currentUserId)
                    .map(PostReaction::getType)
                    .orElse(null);

            if (current == null) {
                if (postReactionRepository.insertIfAbsent(postId, currentUserId, targetType.name()) == 1) {
                    addToCounts(postId, targetType);
                    publishToggled(post, currentUserId, null, targetType);
                    return buildResponse(postId, true, targetType);
                }
            } else if (current == targetType) {
                if (postReactionRepository.removeReaction(postId, currentUserId, targetType) == 1) {
                    removeFromCounts(postId, targetType);
                    publishToggled(post, currentUserId, targetType, null);
                    return buildResponse(postId, false, null);
                }
            } else {
                if (postReactionRepository.changeType(postId, currentUserId, current, targetType) == 1) {
                    moveCounts(postId, current, targetType);
                    publishToggled(post, currentUserId, current, targetType);
                    return buildResponse(postId, true, targetType);
                }
            }
        }

        throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
    }

    private void publishToggled(Post post, UUID userId, ReactionType previous, ReactionType current) {
        eventPublisher.publishEvent(new ReactionToggled(
                post.getId(),
                post.getAuthorId(),
                userId,
                previous,
                current,
                Instant.now()
        ));
    }

    private void addToCounts(UUID postId, ReactionType type) {
        postReactionCountRepository.increment(postId, type.name());
        postRepository.incrementReactionCount(postId);
    }

    private void removeFromCounts(UUID postId, ReactionType type) {
        postReactionCountRepository.decrement(postId, type);
        postRepository.decrementReactionCount(postId);
    }

    /**
     * Đổi loại: tổng không đổi. LUÔN cập nhật theo thứ tự enum cố định để hai request
     * đổi ngược chiều (LIKE->LOVE và LOVE->LIKE) không khóa chéo nhau (deadlock).
     */
    private void moveCounts(UUID postId, ReactionType from, ReactionType to) {
        if (from.ordinal() < to.ordinal()) {
            postReactionCountRepository.decrement(postId, from);
            postReactionCountRepository.increment(postId, to.name());
        } else {
            postReactionCountRepository.increment(postId, to.name());
            postReactionCountRepository.decrement(postId, from);
        }
    }

    private ReactionResponse buildResponse(UUID postId, boolean reacted, ReactionType currentUserReaction) {

        Map<ReactionType, Long> reactionCounts = new EnumMap<>(ReactionType.class);
        long total = 0;

        for (PostReactionCount row : postReactionCountRepository.findByPostId(postId)) {
            if (row.getReactionCount() > 0) {
                reactionCounts.put(row.getId().getType(), row.getReactionCount());
                total += row.getReactionCount();
            }
        }

        return ReactionResponse.builder()
                .reacted(reacted)
                .currentUserReaction(currentUserReaction)
                .totalReactions(total)
                .reactionCounts(reactionCounts)
                .build();
    }

    /**
     * Lấy danh sách user đã reaction Post (hỗ trợ phân trang và lọc theo type).
     */
    @Override
    @Transactional(readOnly = true)
    public Page<ReactionUserResponse> getPostReactions(UUID postId, UUID viewerId, ReactionType type, Pageable pageable) {
        // 1. Post phải tồn tại, ACTIVE và người xem được phép xem (nếu không: 404)
        postAccessPolicy.requireViewablePost(viewerId, postId);

        // 2. Query reactions
        Page<PostReaction> reactionsPage = (type == null)
                ? postReactionRepository.findByPostIdOrderByCreatedAtDesc(postId, pageable)
                : postReactionRepository.findByPostIdAndTypeOrderByCreatedAtDesc(postId, type, pageable);

        if (reactionsPage.isEmpty()) {
            return Page.empty(pageable);
        }

        // 3. Batch load thông tin user qua UserQueryApi (2 query cho cả trang, tránh N+1)
        List<UUID> userIds = reactionsPage.getContent().stream()
                .map(PostReaction::getUserId)
                .distinct()
                .toList();

        Map<UUID, UserSummary> userMap = userQueryApi.findSummaries(userIds);

        // 4. Map DTO
        return reactionsPage.map(reaction -> {
            UserSummary user = userMap.get(reaction.getUserId());

            return ReactionUserResponse.builder()
                    .reactionId(reaction.getId())
                    .userId(reaction.getUserId())
                    .username(user != null ? user.username() : "Unknown")
                    .fullName(user != null ? user.fullName() : null)
                    .avatarUrl(user != null ? FileUrls.of(user.avatarFileId()) : null)
                    .reactionType(reaction.getType())
                    .createdAt(reaction.getCreatedAt())
                    .build();
        });
    }
}