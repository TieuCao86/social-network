package com.socialnetwork.module.comment.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.comment.dto.request.CommentMediaRequest;
import com.socialnetwork.module.comment.dto.request.CreateCommentRequest;
import com.socialnetwork.module.comment.dto.request.UpdateCommentRequest;
import com.socialnetwork.module.comment.dto.response.CommentAuthorResponse;
import com.socialnetwork.module.comment.dto.response.CommentMediaResponse;
import com.socialnetwork.module.comment.dto.response.CommentResponse;
import com.socialnetwork.module.comment.entity.Comment;
import com.socialnetwork.module.comment.entity.CommentMedia;
import com.socialnetwork.module.comment.entity.CommentStatus;
import com.socialnetwork.module.comment.mapper.CommentMapper;
import com.socialnetwork.module.comment.repository.CommentMediaRepository;
import com.socialnetwork.module.comment.repository.CommentRepository;
import com.socialnetwork.module.comment.service.CommentService;
import com.socialnetwork.module.post.entity.enums.PostStatus;
import com.socialnetwork.module.post.policy.PostAccessPolicy;
import com.socialnetwork.module.post.repository.PostRepository;
import com.socialnetwork.module.user.entity.User;
import com.socialnetwork.module.user.entity.UserProfile;
import com.socialnetwork.module.user.repository.UserProfileRepository;
import com.socialnetwork.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final CommentMediaRepository commentMediaRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CommentMapper commentMapper;
    private final PostAccessPolicy postAccessPolicy;
    private final PostRepository postRepository;

    // ============================================================
    // CREATE COMMENT
    // ============================================================

    @Override
    @Transactional
    public CommentResponse createComment(UUID currentUserId, UUID postId, CreateCommentRequest request) {
        boolean hasContent = request.getContent() != null && !request.getContent().isBlank();
        boolean hasMedia = request.getMediaList() != null && !request.getMediaList().isEmpty();

        if (!hasContent && !hasMedia) {
            throw new BusinessException(ErrorCode.COMMENT_CONTENT_REQUIRED);
        }

        // Bài viết phải tồn tại, ACTIVE và người dùng được phép xem (nếu không: 404)
        postAccessPolicy.requireViewablePost(currentUserId, postId);

        if (request.getParentId() != null) {
            Comment parentComment = commentRepository.findById(request.getParentId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.PARENT_COMMENT_NOT_FOUND));

            if (parentComment.getStatus() != CommentStatus.ACTIVE) {
                throw new BusinessException(ErrorCode.PARENT_COMMENT_DELETED);
            }

            if (!parentComment.getPostId().equals(postId)) {
                throw new BusinessException(ErrorCode.PARENT_COMMENT_NOT_FOUND);
            }
        }

        Comment comment = commentMapper.toEntity(request);
        comment.setPostId(postId);
        comment.setUserId(currentUserId);
        comment.setStatus(CommentStatus.ACTIVE);

        comment = commentRepository.save(comment);

        // Save Media
        if (hasMedia) {

            List<CommentMedia> mediaList = new ArrayList<>();

            for (int i = 0; i < request.getMediaList().size(); i++) {

                CommentMediaRequest mediaRequest =
                        request.getMediaList().get(i);

                CommentMedia media =
                        CommentMedia.builder()
                                .commentId(comment.getId())
                                .fileId(mediaRequest.getFileId())
                                .type(mediaRequest.getType())
                                .sortOrder(i)
                                .build();

                mediaList.add(media);
            }

            commentMediaRepository.saveAll(mediaList);
        }

        CommentResponse response = toResponse(comment);

        // Tăng bộ đếm ở bước CUỐI để giữ khóa dòng `posts` ngắn nhất.
        // Điều kiện status = ACTIVE nằm trong chính câu UPDATE nên việc kiểm tra
        // và tăng là một bước nguyên tử. 0 dòng = bài vừa bị xóa giữa chừng,
        // ném lỗi để rollback luôn comment vừa tạo.
        if (postRepository.incrementCommentCount(postId, PostStatus.ACTIVE) == 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        return response;
    }

    // ============================================================
    // UPDATE COMMENT
    // ============================================================

    @Override
    @Transactional
    public CommentResponse updateComment(UUID currentUserId, UUID commentId, UpdateCommentRequest request) {
        Comment comment = getComment(commentId);

        validateOwner(comment, currentUserId);
        validateActive(comment);

        boolean hasContent = request.getContent() != null && !request.getContent().isBlank();
        boolean hasMedia = request.getMediaList() != null && !request.getMediaList().isEmpty();

        if (!hasContent && !hasMedia) {
            throw new BusinessException(ErrorCode.COMMENT_CONTENT_REQUIRED);
        }

        commentMapper.update(request, comment);

        // Xóa media cũ
        commentMediaRepository.deleteByCommentId(comment.getId());

        // Lưu media mới
        if (hasMedia) {

            List<CommentMedia> mediaList =
                    IntStream.range(0, request.getMediaList().size())
                            .mapToObj(i -> {
                                CommentMediaRequest mediaRequest =
                                        request.getMediaList().get(i);

                                return CommentMedia.builder()
                                        .commentId(comment.getId())
                                        .fileId(mediaRequest.getFileId())
                                        .type(mediaRequest.getType())
                                        .sortOrder(i)
                                        .build();
                            })
                            .collect(Collectors.toList());

            commentMediaRepository.saveAll(mediaList);
        }

        return toResponse(comment);
    }

    // ============================================================
    // DELETE COMMENT
    // ============================================================

    @Override
    @Transactional
    public void deleteComment(UUID currentUserId, UUID commentId) {
        Comment comment = commentRepository.findByIdForUpdate(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));

        validateOwner(comment, currentUserId);
        validateActive(comment);

        comment.setStatus(CommentStatus.DELETED);

        // flushAutomatically ghi status DELETED xuống DB trước khi trừ bộ đếm
        postRepository.decrementCommentCount(comment.getPostId());
    }

    // ============================================================
    // GET REPLIES
    // ============================================================

    @Override
    public Page<CommentResponse> getComments(UUID currentUserId, UUID postId, Pageable pageable) {
        postAccessPolicy.requireViewablePost(currentUserId, postId);

        return toResponsePage(
                commentRepository.findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                        postId, CommentStatus.ACTIVE, pageable)
        );
    }

    @Override
    public Page<CommentResponse> getReplies(UUID currentUserId, UUID commentId, Pageable pageable) {
        Comment comment = getComment(commentId);
        postAccessPolicy.requireViewablePost(currentUserId, comment.getPostId());
        validateActive(comment);

        return toResponsePage(
                commentRepository.findByParentIdAndStatusOrderByCreatedAtAsc(
                        commentId, CommentStatus.ACTIVE, pageable)
        );
    }

    // ============================================================
    // COUNTS
    // ============================================================

    @Override
    public long countComments(UUID currentUserId, UUID postId) {
        postAccessPolicy.requireViewablePost(currentUserId, postId);

        return commentRepository.countByPostIdAndStatus(postId, CommentStatus.ACTIVE);
    }

    @Override
    public long countReplies(UUID currentUserId, UUID commentId) {
        Comment comment = getComment(commentId);
        postAccessPolicy.requireViewablePost(currentUserId, comment.getPostId());

        return commentRepository.countByParentIdAndStatus(commentId, CommentStatus.ACTIVE);
    }

    // ============================================================
    // MAPPING COMMENT → RESPONSE (gom query theo lô)
    // ============================================================

    /** Một comment: dùng chung đường batch với danh sách 1 phần tử. */
    private CommentResponse toResponse(Comment comment) {
        return toResponses(List.of(comment)).get(0);
    }

    private Page<CommentResponse> toResponsePage(Page<Comment> page) {
        return new PageImpl<>(
                toResponses(page.getContent()),
                page.getPageable(),
                page.getTotalElements()
        );
    }

    /**
     * Map cả danh sách comment với đúng 4 query bất kể số lượng:
     * user, profile, media, số reply (thay vì 4 query cho MỖI comment).
     * Giữ nguyên thứ tự đầu vào.
     */
    private List<CommentResponse> toResponses(List<Comment> comments) {

        if (comments.isEmpty()) {
            return List.of();
        }

        List<UUID> commentIds = comments.stream()
                .map(Comment::getId)
                .toList();

        List<UUID> userIds = comments.stream()
                .map(Comment::getUserId)
                .distinct()
                .toList();

        Map<UUID, User> userMap = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<UUID, UserProfile> profileMap = userProfileRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserProfile::getUserId, Function.identity()));

        // Query đã sắp xếp theo (commentId, sortOrder) nên mỗi nhóm giữ đúng thứ tự media
        Map<UUID, List<CommentMediaResponse>> mediaMap =
                commentMediaRepository
                        .findByCommentIdInOrderByCommentIdAscSortOrderAsc(commentIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                CommentMedia::getCommentId,
                                Collectors.mapping(
                                        commentMapper::toMediaResponse,
                                        Collectors.toList()
                                )
                        ));

        Map<UUID, Long> replyCountMap =
                commentRepository
                        .countRepliesByParentIds(commentIds, CommentStatus.ACTIVE)
                        .stream()
                        .collect(Collectors.toMap(
                                CommentRepository.ReplyCountView::getParentId,
                                CommentRepository.ReplyCountView::getTotal
                        ));

        return comments.stream()
                .map(comment -> {
                    User user = userMap.get(comment.getUserId());
                    if (user == null) {
                        throw new BusinessException(ErrorCode.USER_NOT_FOUND);
                    }

                    UserProfile profile = profileMap.get(comment.getUserId());

                    CommentResponse response = commentMapper.toResponse(comment);

                    response.setAuthor(
                            CommentAuthorResponse.builder()
                                    .userId(user.getId())
                                    .username(user.getUsername())
                                    .fullName(profile != null ? profile.getFullName() : null)
                                    .avatarFileId(profile != null ? profile.getAvatarFileId() : null)
                                    .build()
                    );

                    response.setMediaList(
                            mediaMap.getOrDefault(comment.getId(), List.of())
                    );

                    response.setReplyCount(
                            replyCountMap.getOrDefault(comment.getId(), 0L)
                    );

                    return response;
                })
                .toList();
    }

    // ============================================================
    // COMMON
    // ============================================================

    private Comment getComment(UUID commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
    }

    private void validateOwner(Comment comment, UUID currentUserId) {
        if (!comment.getUserId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_OWNER);
        }
    }

    private void validateActive(Comment comment) {
        if (comment.getStatus() != CommentStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.COMMENT_DELETED);
        }
    }
}