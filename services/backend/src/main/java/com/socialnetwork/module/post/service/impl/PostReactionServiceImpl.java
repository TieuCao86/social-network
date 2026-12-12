package com.socialnetwork.module.post.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.util.FileUrls;
import com.socialnetwork.module.post.dto.response.ReactionResponse;
import com.socialnetwork.module.post.dto.response.ReactionUserResponse;
import com.socialnetwork.module.post.entity.PostReaction;
import com.socialnetwork.module.post.entity.PostReactionCount;
import com.socialnetwork.module.post.entity.enums.ReactionType;
import com.socialnetwork.module.post.policy.PostAccessPolicy;
import com.socialnetwork.module.post.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.repository.PostReactionRepository;
import com.socialnetwork.module.post.repository.PostRepository;
import com.socialnetwork.module.post.service.PostReactionService;
import com.socialnetwork.module.user.entity.User;
import com.socialnetwork.module.user.entity.UserProfile;
import com.socialnetwork.module.user.repository.UserProfileRepository;
import com.socialnetwork.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostReactionServiceImpl implements PostReactionService {

    private static final int MAX_ATTEMPTS = 3;

    private final PostRepository postRepository;
    private final PostReactionRepository postReactionRepository;
    private final PostReactionCountRepository postReactionCountRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PostAccessPolicy postAccessPolicy;

    @Override
    @Transactional
    public ReactionResponse toggleReaction(UUID postId, UUID currentUserId, ReactionType type) {

        // 1. Bài phải tồn tại, ACTIVE và người dùng được phép xem (nếu không: 404).
        //    Chỉ đọc, KHÔNG khóa dòng.
        postAccessPolicy.requireViewablePost(currentUserId, postId);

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
                    return buildResponse(postId, true, targetType);
                }
            } else if (current == targetType) {
                if (postReactionRepository.removeReaction(postId, currentUserId, targetType) == 1) {
                    removeFromCounts(postId, targetType);
                    return buildResponse(postId, false, null);
                }
            } else {
                if (postReactionRepository.changeType(postId, currentUserId, current, targetType) == 1) {
                    moveCounts(postId, current, targetType);
                    return buildResponse(postId, true, targetType);
                }
            }
        }

        throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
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

        // 3. Batch load User và UserProfile: 2 query cho cả trang, tránh N+1
        List<UUID> userIds = reactionsPage.getContent().stream()
                .map(PostReaction::getUserId)
                .distinct()
                .toList();

        Map<UUID, User> userMap = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<UUID, UserProfile> profileMap = userProfileRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserProfile::getUserId, Function.identity()));

        // 4. Map DTO
        return reactionsPage.map(reaction -> {
            User user = userMap.get(reaction.getUserId());
            UserProfile profile = profileMap.get(reaction.getUserId());

            return ReactionUserResponse.builder()
                    .reactionId(reaction.getId())
                    .userId(reaction.getUserId())
                    .username(user != null ? user.getUsername() : "Unknown")
                    .fullName(profile != null ? profile.getFullName() : null)
                    .avatarUrl(profile != null ? FileUrls.of(profile.getAvatarFileId()) : null)
                    .reactionType(reaction.getType())
                    .createdAt(reaction.getCreatedAt())
                    .build();
        });
    }
}