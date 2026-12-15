package com.socialnetwork.module.comment.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.comment.internal.dto.request.CreateCommentRequest;
import com.socialnetwork.module.comment.internal.dto.request.UpdateCommentRequest;
import com.socialnetwork.module.comment.internal.dto.response.CommentMediaResponse;
import com.socialnetwork.module.comment.internal.dto.response.CommentResponse;
import com.socialnetwork.module.comment.internal.entity.Comment;
import com.socialnetwork.module.comment.internal.entity.CommentMedia;
import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import com.socialnetwork.module.comment.internal.mapper.CommentMapper;
import com.socialnetwork.module.comment.internal.repository.CommentMediaRepository;
import com.socialnetwork.module.comment.internal.repository.CommentRepository;
import com.socialnetwork.module.comment.api.event.CommentCreated;
import com.socialnetwork.module.comment.api.event.CommentDeleted;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.post.api.PostRef;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private CommentMapper commentMapper;

    @Mock
    private UserQueryApi userQueryApi;

    @Mock
    private CommentMediaRepository commentMediaRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private PostQueryApi postQueryApi;

    @InjectMocks
    private CommentServiceImpl commentService;

    private UUID currentUserId;
    private UUID otherUserId;
    private UUID postId;
    private UUID commentId;
    private UUID parentCommentId;

    private Comment sampleComment;
    private Comment parentComment;
    private CommentResponse sampleResponse;

    @BeforeEach
    void setUp() {

        currentUserId = UUID.randomUUID();
        otherUserId = UUID.randomUUID();

        postId = UUID.randomUUID();
        commentId = UUID.randomUUID();
        parentCommentId = UUID.randomUUID();

        sampleResponse = CommentResponse.builder()
                .commentId(commentId)
                .postId(postId)
                .content("Đây là comment test")
                .status(CommentStatus.ACTIVE)
                .build();

        parentComment = Comment.builder()
                .id(parentCommentId)
                .postId(postId)
                .userId(otherUserId)
                .parentId(null)
                .content("Comment cha")
                .status(CommentStatus.ACTIVE)
                .build();

        sampleComment = Comment.builder()
                .id(commentId)
                .postId(postId)
                .userId(currentUserId)
                .parentId(null)
                .content("Đây là comment test")
                .status(CommentStatus.ACTIVE)
                .build();

        // Mặc định: người dùng được phép xem bài viết. Các test phân quyền
        // ở cuối file ghi đè bằng thenThrow(...).
        lenient().when(postQueryApi.requireViewablePost(any(), any()))
                .thenReturn(new PostRef(postId, otherUserId));

        lenient().when(userQueryApi.findSummaries(any()))
                .thenReturn(Map.of(
                        currentUserId,
                        new UserSummary(currentUserId, "test_user", null, null)
                ));
    }

    // ============================================================
    // 1. CREATE COMMENT
    // ============================================================

    @Nested
    @DisplayName("createComment()")
    class CreateCommentTests {

        @Test
        @DisplayName("Tạo comment gốc thành công")
        void createComment_Root_Success() {

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Comment mới")
                    .parentId(null)
                    .build();

            Comment comment = Comment.builder()
                    .postId(postId)
                    .userId(currentUserId)
                    .content("Comment mới")
                    .status(CommentStatus.ACTIVE)
                    .build();

            when(commentMapper.toEntity(request))
                    .thenReturn(comment);

            when(commentRepository.save(comment))
                    .thenReturn(sampleComment);

            when(commentMapper.toResponse(sampleComment))
                    .thenReturn(sampleResponse);

            CommentResponse result =
                    commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    );

            assertNotNull(result);
            assertEquals(sampleResponse.getCommentId(), result.getCommentId());

            verify(commentMapper).toEntity(request);
            verify(commentRepository).save(comment);
            verify(commentMapper).toResponse(sampleComment);

            ArgumentCaptor<CommentCreated> event = ArgumentCaptor.forClass(CommentCreated.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertEquals(postId, event.getValue().postId());
            assertEquals(otherUserId, event.getValue().postAuthorId());
            assertEquals(currentUserId, event.getValue().authorId());
            assertFalse(event.getValue().isReply());
        }

        @Test
        @DisplayName("Tạo reply thành công khi comment cha tồn tại")
        void createComment_Reply_Success() {

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Reply")
                    .parentId(parentCommentId)
                    .build();

            Comment reply = Comment.builder()
                    .postId(postId)
                    .userId(currentUserId)
                    .parentId(parentCommentId)
                    .content("Reply")
                    .status(CommentStatus.ACTIVE)
                    .build();

            when(commentRepository.findById(parentCommentId))
                    .thenReturn(Optional.of(parentComment));

            when(commentMapper.toEntity(request))
                    .thenReturn(reply);

            when(commentRepository.save(reply))
                    .thenReturn(sampleComment);

            when(commentMapper.toResponse(sampleComment))
                    .thenReturn(sampleResponse);

            CommentResponse result =
                    commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    );

            assertNotNull(result);

            verify(commentRepository)
                    .findById(parentCommentId);

            verify(commentRepository)
                    .save(reply);

            ArgumentCaptor<CommentCreated> event = ArgumentCaptor.forClass(CommentCreated.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertTrue(event.getValue().isReply());
            assertEquals(parentCommentId, event.getValue().parentCommentId());
            assertEquals(otherUserId, event.getValue().parentAuthorId());
        }

        @Test
        @DisplayName("Reply thất bại khi không tìm thấy comment cha")
        void createComment_ParentNotFound_ThrowsException() {

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Reply")
                    .parentId(parentCommentId)
                    .build();

            when(commentRepository.findById(parentCommentId))
                    .thenReturn(Optional.empty());

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.PARENT_COMMENT_NOT_FOUND,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .save(any());

        }

        @Test
        @DisplayName("Reply thất bại khi comment cha đã bị xóa")
        void createComment_ParentDeleted_ThrowsException() {

            parentComment.setStatus(CommentStatus.DELETED);

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Reply")
                    .parentId(parentCommentId)
                    .build();

            when(commentRepository.findById(parentCommentId))
                    .thenReturn(Optional.of(parentComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.PARENT_COMMENT_DELETED,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .save(any());

        }

        @Test
        @DisplayName("Reply thất bại khi comment cha thuộc post khác")
        void createComment_ParentDifferentPost_ThrowsException() {

            parentComment.setPostId(UUID.randomUUID());

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Reply")
                    .parentId(parentCommentId)
                    .build();

            when(commentRepository.findById(parentCommentId))
                    .thenReturn(Optional.of(parentComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.PARENT_COMMENT_NOT_FOUND,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .save(any());

        }
    }

    // ============================================================
    // 2. UPDATE COMMENT
    // ============================================================

    @Nested
    @DisplayName("updateComment()")
    class UpdateCommentTests {

        @Test
        @DisplayName("Cập nhật comment thành công")
        void updateComment_Success() {

            UpdateCommentRequest request = UpdateCommentRequest.builder()
                    .content("Nội dung mới")
                    .build();

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            doNothing()
                    .when(commentMapper)
                    .update(request, sampleComment);

            when(commentMapper.toResponse(sampleComment))
                    .thenReturn(sampleResponse);

            CommentResponse result =
                    commentService.updateComment(
                            currentUserId,
                            commentId,
                            request
                    );

            assertNotNull(result);

            verify(commentRepository)
                    .findById(commentId);

            verify(commentMapper)
                    .update(request, sampleComment);

            verify(commentMapper)
                    .toResponse(sampleComment);
        }

        @Test
        @DisplayName("Cập nhật thất bại khi không tìm thấy comment")
        void updateComment_NotFound_ThrowsException() {

            UpdateCommentRequest request = UpdateCommentRequest.builder()
                    .content("Nội dung mới")
                    .build();

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.empty());

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.updateComment(
                            currentUserId,
                            commentId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_NOT_FOUND,
                    exception.getErrorCode()
            );

            verify(commentMapper, never())
                    .update(any(), any());
        }

        @Test
        @DisplayName("Cập nhật thất bại khi không phải chủ comment")
        void updateComment_NotOwner_ThrowsException() {

            UpdateCommentRequest request = UpdateCommentRequest.builder()
                    .content("Nội dung mới")
                    .build();

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.updateComment(
                            otherUserId,
                            commentId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_NOT_OWNER,
                    exception.getErrorCode()
            );

            verify(commentMapper, never())
                    .update(any(), any());
        }

        @Test
        @DisplayName("Cập nhật thất bại khi comment đã bị xóa")
        void updateComment_Deleted_ThrowsException() {

            sampleComment.setStatus(CommentStatus.DELETED);

            UpdateCommentRequest request = UpdateCommentRequest.builder()
                    .content("Nội dung mới")
                    .build();

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.updateComment(
                            currentUserId,
                            commentId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_DELETED,
                    exception.getErrorCode()
            );

            verify(commentMapper, never())
                    .update(any(), any());
        }
    }

    // ============================================================
    // 3. DELETE COMMENT
    // ============================================================

    @Nested
    @DisplayName("deleteComment()")
    class DeleteCommentTests {

        @Test
        @DisplayName("Xóa comment thành công bằng soft delete và giảm comment_count")
        void deleteComment_Success() {

            when(commentRepository.findByIdForUpdate(commentId))
                    .thenReturn(Optional.of(sampleComment));

            commentService.deleteComment(
                    currentUserId,
                    commentId
            );

            assertEquals(
                    CommentStatus.DELETED,
                    sampleComment.getStatus()
            );

            verify(commentRepository)
                    .findByIdForUpdate(commentId);

            ArgumentCaptor<CommentDeleted> event = ArgumentCaptor.forClass(CommentDeleted.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertEquals(commentId, event.getValue().commentId());
            assertEquals(postId, event.getValue().postId());

            verify(commentRepository, never())
                    .delete(any());
        }

        @Test
        @DisplayName("Xóa thất bại khi không tìm thấy comment")
        void deleteComment_NotFound_ThrowsException() {

            when(commentRepository.findByIdForUpdate(commentId))
                    .thenReturn(Optional.empty());

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.deleteComment(
                            currentUserId,
                            commentId
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_NOT_FOUND,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .delete(any());

        }

        @Test
        @DisplayName("Xóa thất bại khi không phải chủ comment")
        void deleteComment_NotOwner_ThrowsException() {

            when(commentRepository.findByIdForUpdate(commentId))
                    .thenReturn(Optional.of(sampleComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.deleteComment(
                            otherUserId,
                            commentId
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_NOT_OWNER,
                    exception.getErrorCode()
            );

            assertEquals(
                    CommentStatus.ACTIVE,
                    sampleComment.getStatus()
            );

        }

        @Test
        @DisplayName("Xóa thất bại khi comment đã bị xóa (không trừ bộ đếm lần nữa)")
        void deleteComment_AlreadyDeleted_ThrowsException() {

            sampleComment.setStatus(CommentStatus.DELETED);

            when(commentRepository.findByIdForUpdate(commentId))
                    .thenReturn(Optional.of(sampleComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.deleteComment(
                            currentUserId,
                            commentId
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_DELETED,
                    exception.getErrorCode()
            );

        }
    }

    // ============================================================
    // 4. GET COMMENTS
    // ============================================================

    @Nested
    @DisplayName("getComments()")
    class GetCommentsTests {

        private final Pageable pageable =
                PageRequest.of(0, 10);

        @Test
        @DisplayName("Lấy danh sách comment của post thành công")
        void getComments_Success() {

            Page<Comment> page =
                    new PageImpl<>(
                            List.of(sampleComment),
                            pageable,
                            1
                    );

            when(commentRepository
                    .findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                            postId,
                            CommentStatus.ACTIVE,
                            pageable
                    ))
                    .thenReturn(page);

            when(commentMapper.toResponse(sampleComment))
                    .thenReturn(sampleResponse);

            Page<CommentResponse> result =
                    commentService.getComments(
                            currentUserId,
                            postId,
                            pageable
                    );

            assertNotNull(result);
            assertEquals(1, result.getTotalElements());
            assertEquals(
                    sampleResponse.getCommentId(),
                    result.getContent().get(0).getCommentId()
            );

            verify(commentRepository)
                    .findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                            postId,
                            CommentStatus.ACTIVE,
                            pageable
                    );
        }

        @Test
        @DisplayName("Không có comment trả về page rỗng")
        void getComments_Empty() {

            Page<Comment> page =
                    new PageImpl<>(
                            List.of(),
                            pageable,
                            0
                    );

            when(commentRepository.findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                    postId,
                    CommentStatus.ACTIVE,
                    pageable
            )).thenReturn(page);

            Page<CommentResponse> result =
                    commentService.getComments(
                            currentUserId,
                            postId,
                            pageable
                    );

            assertNotNull(result);
            assertTrue(result.isEmpty());
            assertEquals(0, result.getTotalElements());
        }
    }

    // ============================================================
    // 5. GET REPLIES
    // ============================================================

    @Nested
    @DisplayName("getReplies()")
    class GetRepliesTests {

        private final Pageable pageable =
                PageRequest.of(0, 10);

        @Test
        @DisplayName("Lấy replies thành công")
        void getReplies_Success() {

            Comment reply = Comment.builder()
                    .id(UUID.randomUUID())
                    .postId(postId)
                    .userId(currentUserId)
                    .parentId(commentId)
                    .content("Reply")
                    .status(CommentStatus.ACTIVE)
                    .build();

            CommentResponse replyResponse =
                    CommentResponse.builder()
                            .commentId(reply.getId())
                            .parentId(commentId)
                            .content("Reply")
                            .status(CommentStatus.ACTIVE)
                            .build();

            Page<Comment> page =
                    new PageImpl<>(
                            List.of(reply),
                            pageable,
                            1
                    );

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            when(commentRepository.findByParentIdAndStatusOrderByCreatedAtAsc(
                    commentId,
                    CommentStatus.ACTIVE,
                    pageable
            )).thenReturn(page);

            when(commentMapper.toResponse(reply))
                    .thenReturn(replyResponse);

            Page<CommentResponse> result =
                    commentService.getReplies(
                            currentUserId,
                            commentId,
                            pageable
                    );

            assertNotNull(result);
            assertEquals(1, result.getTotalElements());

            verify(commentRepository)
                    .findById(commentId);

            verify(commentRepository)
                    .findByParentIdAndStatusOrderByCreatedAtAsc(
                            commentId,
                            CommentStatus.ACTIVE,
                            pageable
                    );
        }

        @Test
        @DisplayName("Lấy replies thất bại khi comment cha không tồn tại")
        void getReplies_ParentNotFound_ThrowsException() {

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.empty());

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.getReplies(
                            currentUserId,
                            commentId,
                            pageable
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_NOT_FOUND,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .findByParentIdAndStatusOrderByCreatedAtAsc(
                            any(),
                            any(),
                            any()
                    );
        }

        @Test
        @DisplayName("Lấy replies thất bại khi comment cha đã bị xóa")
        void getReplies_ParentDeleted_ThrowsException() {

            sampleComment.setStatus(CommentStatus.DELETED);

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> commentService.getReplies(
                            currentUserId,
                            commentId,
                            pageable
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_DELETED,
                    exception.getErrorCode()
            );

            verify(commentRepository, never())
                    .findByParentIdAndStatusOrderByCreatedAtAsc(
                            any(),
                            any(),
                            any()
                    );
        }
    }

    // ============================================================
    // 6. COUNT COMMENTS
    // ============================================================

    @Nested
    @DisplayName("countComments()")
    class CountCommentsTests {

        @Test
        @DisplayName("Đếm tất cả comment + reply của post")
        void countComments_Success() {

            when(commentRepository.countByPostIdAndStatus(
                    postId,
                    CommentStatus.ACTIVE
            )).thenReturn(10L);

            long result =
                    commentService.countComments(currentUserId, postId);

            assertEquals(10L, result);

            verify(commentRepository)
                    .countByPostIdAndStatus(
                            postId,
                            CommentStatus.ACTIVE
                    );
        }

        @Test
        @DisplayName("Không có comment trả về 0")
        void countComments_Empty_ReturnsZero() {

            when(commentRepository.countByPostIdAndStatus(
                    postId,
                    CommentStatus.ACTIVE
            )).thenReturn(0L);

            long result =
                    commentService.countComments(currentUserId, postId);

            assertEquals(0L, result);
        }
    }

    // ============================================================
    // 7. COUNT REPLIES
    // ============================================================

    @Nested
    @DisplayName("countReplies()")
    class CountRepliesTests {

        @Test
        @DisplayName("Đếm số replies của comment")
        void countReplies_Success() {

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            when(commentRepository.countByParentIdAndStatus(
                    commentId,
                    CommentStatus.ACTIVE
            )).thenReturn(5L);

            long result =
                    commentService.countReplies(currentUserId, commentId);

            assertEquals(5L, result);

            verify(commentRepository)
                    .countByParentIdAndStatus(
                            commentId,
                            CommentStatus.ACTIVE
                    );
        }

        @Test
        @DisplayName("Không có reply trả về 0")
        void countReplies_Empty_ReturnsZero() {

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            when(commentRepository.countByParentIdAndStatus(
                    commentId,
                    CommentStatus.ACTIVE
            )).thenReturn(0L);

            long result =
                    commentService.countReplies(currentUserId, commentId);

            assertEquals(0L, result);
        }
    }

    // ============================================================
    // 8. PHÂN QUYỀN XEM BÀI VIẾT (PostAccessPolicy)
    // ============================================================

    @Nested
    @DisplayName("Phân quyền xem bài viết")
    class PostAccessTests {

        private final Pageable pageable = PageRequest.of(0, 10);

        private void denyAccess() {
            when(postQueryApi.requireViewablePost(currentUserId, postId))
                    .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        }

        private void assertNotFound(
                org.junit.jupiter.api.function.Executable action
        ) {
            BusinessException ex =
                    assertThrows(BusinessException.class, action);

            assertEquals(
                    ErrorCode.RESOURCE_NOT_FOUND,
                    ex.getErrorCode()
            );
        }

        @Test
        @DisplayName("createComment - Không xem được bài -> 404, không lưu comment, không tăng bộ đếm")
        void createComment_NotViewable_ThrowsNotFound() {

            denyAccess();

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("Comment vào bài riêng tư")
                    .build();

            assertNotFound(() -> commentService.createComment(
                    currentUserId,
                    postId,
                    request
            ));

            verify(commentRepository, never()).save(any());
            verifyNoInteractions(commentMapper, commentMediaRepository);
        }

        @Test
        @DisplayName("createComment - Nội dung rỗng vẫn báo lỗi validate như cũ, không tra quyền")
        void createComment_EmptyContent_FailsBeforeAccessCheck() {

            CreateCommentRequest request = CreateCommentRequest.builder()
                    .content("  ")
                    .build();

            BusinessException ex = assertThrows(
                    BusinessException.class,
                    () -> commentService.createComment(
                            currentUserId,
                            postId,
                            request
                    )
            );

            assertEquals(
                    ErrorCode.COMMENT_CONTENT_REQUIRED,
                    ex.getErrorCode()
            );

            verifyNoInteractions(postQueryApi);
        }

        @Test
        @DisplayName("getComments - Không xem được bài -> 404, không đọc comment")
        void getComments_NotViewable_ThrowsNotFound() {

            denyAccess();

            assertNotFound(() -> commentService.getComments(
                    currentUserId,
                    postId,
                    pageable
            ));

            verifyNoInteractions(commentRepository, commentMapper);
        }

        @Test
        @DisplayName("getComments - Truyền đúng viewer và postId cho policy")
        void getComments_PassesViewerAndPostToPolicy() {

            when(commentRepository
                    .findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                            postId,
                            CommentStatus.ACTIVE,
                            pageable
                    ))
                    .thenReturn(Page.empty(pageable));

            commentService.getComments(otherUserId, postId, pageable);

            verify(postQueryApi)
                    .requireViewablePost(otherUserId, postId);
        }

        @Test
        @DisplayName("getReplies - Không xem được bài -> 404 (ưu tiên hơn lỗi comment đã xóa)")
        void getReplies_NotViewable_ThrowsNotFound() {

            sampleComment.setStatus(CommentStatus.DELETED);

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            denyAccess();

            assertNotFound(() -> commentService.getReplies(
                    currentUserId,
                    commentId,
                    pageable
            ));

            verify(commentRepository, never())
                    .findByParentIdAndStatusOrderByCreatedAtAsc(
                            any(),
                            any(),
                            any()
                    );
        }

        @Test
        @DisplayName("countComments - Không xem được bài -> 404, không đếm")
        void countComments_NotViewable_ThrowsNotFound() {

            denyAccess();

            assertNotFound(() -> commentService.countComments(
                    currentUserId,
                    postId
            ));

            verifyNoInteractions(commentRepository);
        }

        @Test
        @DisplayName("countReplies - Comment không tồn tại -> COMMENT_NOT_FOUND")
        void countReplies_CommentMissing_ThrowsNotFound() {

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.empty());

            BusinessException ex = assertThrows(
                    BusinessException.class,
                    () -> commentService.countReplies(
                            currentUserId,
                            commentId
                    )
            );

            assertEquals(ErrorCode.COMMENT_NOT_FOUND, ex.getErrorCode());
            verify(commentRepository, never())
                    .countByParentIdAndStatus(any(), any());
        }

        @Test
        @DisplayName("countReplies - Không xem được bài chứa comment -> 404, không đếm")
        void countReplies_NotViewable_ThrowsNotFound() {

            when(commentRepository.findById(commentId))
                    .thenReturn(Optional.of(sampleComment));

            denyAccess();

            assertNotFound(() -> commentService.countReplies(
                    currentUserId,
                    commentId
            ));

            verify(commentRepository, never())
                    .countByParentIdAndStatus(any(), any());
        }

        @Nested
        @DisplayName("Gom query theo lô khi map response")
        class BatchMappingTests {

            private final Pageable pageable = PageRequest.of(0, 10);

            private Comment commentBy(UUID userId, String content) {
                return Comment.builder()
                        .id(UUID.randomUUID())
                        .postId(postId)
                        .userId(userId)
                        .content(content)
                        .status(CommentStatus.ACTIVE)
                        .build();
            }

            private CommentRepository.ReplyCountView replyCount(UUID parentId, long total) {
                return new CommentRepository.ReplyCountView() {
                    @Override
                    public UUID getParentId() {
                        return parentId;
                    }

                    @Override
                    public Long getTotal() {
                        return total;
                    }
                };
            }

            @Test
            @DisplayName("getComments - 3 comment chỉ tốn 1 lần mỗi loại truy vấn, dữ liệu ghép đúng")
            void getComments_BatchesQueriesAndMapsCorrectly() {

                UUID secondUserId = UUID.randomUUID();
                UUID avatarFileId = UUID.randomUUID();

                Comment c1 = commentBy(currentUserId, "một");
                Comment c2 = commentBy(secondUserId, "hai");
                Comment c3 = commentBy(currentUserId, "ba");

                when(commentRepository
                        .findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                                postId, CommentStatus.ACTIVE, pageable))
                        .thenReturn(new PageImpl<>(List.of(c1, c2, c3), pageable, 3));

                when(commentMapper.toResponse(any(Comment.class)))
                        .thenAnswer(inv -> {
                            Comment c = inv.getArgument(0);
                            return CommentResponse.builder()
                                    .commentId(c.getId())
                                    .postId(postId)
                                    .content(c.getContent())
                                    .status(CommentStatus.ACTIVE)
                                    .build();
                        });

                when(commentMapper.toMediaResponse(any(CommentMedia.class)))
                        .thenAnswer(inv -> {
                            CommentMedia m = inv.getArgument(0);
                            return CommentMediaResponse.builder()
                                    .mediaId(m.getId())
                                    .fileId(m.getFileId())
                                    .sortOrder(m.getSortOrder())
                                    .build();
                        });

                when(userQueryApi.findSummaries(any()))
                        .thenReturn(Map.of(
                                currentUserId,
                                new UserSummary(currentUserId, "u1", null, null),
                                secondUserId,
                                new UserSummary(secondUserId, "u2", "User Two", avatarFileId)
                        ));

                when(commentMediaRepository
                        .findByCommentIdInOrderByCommentIdAscSortOrderAsc(any()))
                        .thenReturn(List.of(
                                CommentMedia.builder().id(UUID.randomUUID())
                                        .commentId(c2.getId()).fileId(UUID.randomUUID())
                                        .sortOrder(0).build(),
                                CommentMedia.builder().id(UUID.randomUUID())
                                        .commentId(c2.getId()).fileId(UUID.randomUUID())
                                        .sortOrder(1).build()
                        ));

                when(commentRepository.countRepliesByParentIds(any(), eq(CommentStatus.ACTIVE)))
                        .thenReturn(List.of(replyCount(c1.getId(), 5)));

                Page<CommentResponse> result =
                        commentService.getComments(currentUserId, postId, pageable);

                // Thứ tự và tổng được giữ nguyên
                assertEquals(3, result.getTotalElements());
                assertEquals(
                        List.of(c1.getId(), c2.getId(), c3.getId()),
                        result.getContent().stream().map(CommentResponse::getCommentId).toList()
                );

                CommentResponse r1 = result.getContent().get(0);
                CommentResponse r2 = result.getContent().get(1);
                CommentResponse r3 = result.getContent().get(2);

                // Tác giả
                assertEquals("u1", r1.getAuthor().getUsername());
                assertNull(r1.getAuthor().getFullName());
                assertEquals("u2", r2.getAuthor().getUsername());
                assertEquals("User Two", r2.getAuthor().getFullName());
                assertEquals(avatarFileId, r2.getAuthor().getAvatarFileId());

                // Media ghép đúng comment, đúng thứ tự
                assertTrue(r1.getMediaList().isEmpty());
                assertEquals(2, r2.getMediaList().size());
                assertEquals(0, r2.getMediaList().get(0).getSortOrder());
                assertEquals(1, r2.getMediaList().get(1).getSortOrder());
                assertTrue(r3.getMediaList().isEmpty());

                // Số reply: comment không có trong kết quả GROUP BY là 0
                assertEquals(5L, r1.getReplyCount());
                assertEquals(0L, r2.getReplyCount());
                assertEquals(0L, r3.getReplyCount());

                // Mỗi loại truy vấn đúng 1 lần
                verify(userQueryApi, times(1)).findSummaries(any());
                verify(commentMediaRepository, times(1))
                        .findByCommentIdInOrderByCommentIdAscSortOrderAsc(any());
                verify(commentRepository, times(1))
                        .countRepliesByParentIds(any(), eq(CommentStatus.ACTIVE));

                // Và không còn truy vấn từng comment
                verify(userQueryApi, never()).findSummary(any());
                verify(commentMediaRepository, never())
                        .findByCommentIdOrderBySortOrderAsc(any());
                verify(commentRepository, never())
                        .countByParentIdAndStatus(any(), any());
            }

            @Test
            @DisplayName("getComments - Tác giả không tồn tại -> USER_NOT_FOUND như cũ")
            void getComments_AuthorMissing_ThrowsUserNotFound() {

                Comment orphan = commentBy(UUID.randomUUID(), "mồ côi");

                when(commentRepository
                        .findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
                                postId, CommentStatus.ACTIVE, pageable))
                        .thenReturn(new PageImpl<>(List.of(orphan), pageable, 1));

                when(userQueryApi.findSummaries(any())).thenReturn(Map.of());

                BusinessException ex = assertThrows(
                        BusinessException.class,
                        () -> commentService.getComments(currentUserId, postId, pageable)
                );

                assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
            }
        }
    }
}