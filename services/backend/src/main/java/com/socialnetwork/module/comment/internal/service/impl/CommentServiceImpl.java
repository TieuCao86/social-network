package com.socialnetwork.module.comment.internal.service.impl;

import com.socialnetwork.common.event.UsersMentioned;
import com.socialnetwork.common.text.MentionParser;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.comment.internal.dto.request.CommentMediaRequest;
import com.socialnetwork.module.comment.internal.dto.request.CreateCommentRequest;
import com.socialnetwork.module.comment.internal.dto.request.UpdateCommentRequest;
import com.socialnetwork.module.comment.internal.dto.response.CommentAuthorResponse;
import com.socialnetwork.module.comment.internal.dto.response.CommentMediaResponse;
import com.socialnetwork.module.comment.internal.dto.response.CommentResponse;
import com.socialnetwork.module.comment.internal.entity.Comment;
import com.socialnetwork.module.comment.internal.entity.CommentMedia;
import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import com.socialnetwork.module.comment.internal.mapper.CommentMapper;
import com.socialnetwork.module.comment.internal.repository.CommentMediaRepository;
import com.socialnetwork.module.comment.internal.repository.CommentRepository;
import com.socialnetwork.module.comment.internal.service.CommentService;
import com.socialnetwork.module.comment.api.event.CommentCreated;
import com.socialnetwork.module.comment.api.event.CommentDeleted;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.post.api.PostRef;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final CommentMediaRepository commentMediaRepository;
    private final CommentMapper commentMapper;
    private final UserQueryApi userQueryApi;
    private final PostQueryApi postQueryApi;
    private final ApplicationEventPublisher eventPublisher;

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
        PostRef post = postQueryApi.requireViewablePost(currentUserId, postId);

        UUID parentAuthorId = null;

        if (request.getParentId() != null) {
            Comment parentComment = commentRepository.findById(request.getParentId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.PARENT_COMMENT_NOT_FOUND));

            if (parentComment.getStatus() != CommentStatus.ACTIVE) {
                throw new BusinessException(ErrorCode.PARENT_COMMENT_DELETED);
            }

            if (!parentComment.getPostId().equals(postId)) {
                throw new BusinessException(ErrorCode.PARENT_COMMENT_NOT_FOUND);
            }

            parentAuthorId = parentComment.getUserId();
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

        // comment_count của bài KHÔNG tăng ở đây: CommentCountListener nghe
        // CommentCreated (sau commit, qua event_publication) rồi gọi PostCounterApi.
        eventPublisher.publishEvent(new CommentCreated(
                comment.getId(),
                postId,
                post.authorId(),
                currentUserId,
                request.getParentId(),
                parentAuthorId,
                Instant.now()
        ));

        java.util.Set<String> mentioned = MentionParser.extract(comment.getContent());
        if (!mentioned.isEmpty()) {
            eventPublisher.publishEvent(new UsersMentioned(currentUserId, postId, comment.getId(), mentioned));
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

        // comment_count giảm qua event CommentDeleted (CommentCountListener)
        eventPublisher.publishEvent(new CommentDeleted(
                comment.getId(),
                comment.getPostId(),
                comment.getUserId(),
                Instant.now()
        ));
    }

    // ============================================================
    // GET REPLIES
    // ============================================================

    @Override
    public Page<CommentResponse> getComments(
            UUID currentUserId,
            UUID postId,
            Pageable pageable
    ) {
        postQueryApi.requireViewablePost(currentUserId, postId);

        return toResponsePage(
                commentRepository.findVisibleRootComments(
                        postId,
                        CommentStatus.ACTIVE,
                        CommentStatus.DELETED,
                        pageable
                )
        );
    }

    @Override
    public Page<CommentResponse> getReplies(UUID currentUserId, UUID commentId, Pageable pageable) {
        Comment comment = getComment(commentId);
        postQueryApi.requireViewablePost(currentUserId, comment.getPostId());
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
        postQueryApi.requireViewablePost(currentUserId, postId);

        return commentRepository.countByPostIdAndStatus(postId, CommentStatus.ACTIVE);
    }

    @Override
    public long countReplies(UUID currentUserId, UUID commentId) {
        Comment comment = getComment(commentId);
        postQueryApi.requireViewablePost(currentUserId, comment.getPostId());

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
     * user (kèm profile), media, số reply (thay vì 4 query cho MỖI comment).
     * Giữ nguyên thứ tự đầu vào.
     */
    private List<CommentResponse> toResponses(List<Comment> comments) {

        if (comments.isEmpty()) {
            return List.of();
        }

        List<UUID> commentIds = comments.stream()
                .map(Comment::getId)
                .toList();

        // Chỉ lấy thông tin user của comment ACTIVE.
        List<UUID> userIds = comments.stream()
                .filter(comment -> comment.getStatus() == CommentStatus.ACTIVE)
                .map(Comment::getUserId)
                .distinct()
                .toList();

        Map<UUID, UserSummary> userMap = userIds.isEmpty()
                ? Map.of()
                : userQueryApi.findSummaries(userIds);

        // Chỉ lấy media của comment ACTIVE.
        List<UUID> activeCommentIds = comments.stream()
                .filter(comment -> comment.getStatus() == CommentStatus.ACTIVE)
                .map(Comment::getId)
                .toList();

        Map<UUID, List<CommentMediaResponse>> mediaMap =
                activeCommentIds.isEmpty()
                        ? Map.of()
                        : commentMediaRepository
                        .findByCommentIdInOrderByCommentIdAscSortOrderAsc(activeCommentIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                CommentMedia::getCommentId,
                                Collectors.mapping(
                                        commentMapper::toMediaResponse,
                                        Collectors.toList()
                                )
                        ));

        // Đếm reply ACTIVE.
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

                    CommentResponse response = commentMapper.toResponse(comment);

                    // Comment cha đã bị xóa.
                    if (comment.getStatus() == CommentStatus.DELETED) {

                        response.setContent("Bình luận này đã bị xóa");
                        response.setAuthor(null);
                        response.setMediaList(List.of());

                    } else {

                        UserSummary user = userMap.get(comment.getUserId());

                        if (user == null) {
                            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
                        }

                        response.setAuthor(
                                CommentAuthorResponse.builder()
                                        .userId(user.userId())
                                        .username(user.username())
                                        .fullName(user.fullName())
                                        .avatarFileId(user.avatarFileId())
                                        .build()
                        );

                        response.setMediaList(
                                mediaMap.getOrDefault(comment.getId(), List.of())
                        );
                    }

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