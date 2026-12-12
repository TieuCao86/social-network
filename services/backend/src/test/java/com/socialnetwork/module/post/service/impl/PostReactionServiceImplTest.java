package com.socialnetwork.module.post.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.post.dto.response.ReactionResponse;
import com.socialnetwork.module.post.dto.response.ReactionUserResponse;
import com.socialnetwork.module.post.entity.Post;
import com.socialnetwork.module.post.entity.PostReaction;
import com.socialnetwork.module.post.entity.enums.PostStatus;
import com.socialnetwork.module.post.entity.enums.PostVisibility;
import com.socialnetwork.module.post.entity.enums.ReactionType;
import com.socialnetwork.module.post.policy.PostAccessPolicy;
import com.socialnetwork.module.post.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.repository.PostReactionRepository;
import com.socialnetwork.module.post.repository.PostRepository;
import com.socialnetwork.module.user.repository.UserProfileRepository;
import com.socialnetwork.module.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostReactionServiceImplTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostReactionRepository postReactionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PostAccessPolicy postAccessPolicy;

    @Mock
    private PostReactionCountRepository postReactionCountRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @InjectMocks
    private PostReactionServiceImpl service;

    private UUID postId;
    private UUID authorId;
    private UUID viewerId;
    private Post post;

    @BeforeEach
    void setUp() {
        postId = UUID.randomUUID();
        authorId = UUID.randomUUID();
        viewerId = UUID.randomUUID();

        post = Post.builder()
                .id(postId)
                .authorId(authorId)
                .visibility(PostVisibility.FRIENDS)
                .status(PostStatus.ACTIVE)
                .reactionCount(0L)
                .commentCount(0L)
                .build();
    }

    // ---------------- toggleReaction ----------------

    @Test
    @DisplayName("toggleReaction - Bài không tồn tại hoặc không được phép xem -> 404")
    void toggleReaction_PostMissing_ThrowsNotFound() {

        when(postAccessPolicy.requireViewablePost(viewerId, postId))
                .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.toggleReaction(postId, viewerId, ReactionType.LIKE)
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());

        verifyNoInteractions(postReactionRepository);
    }

    @Test
    @DisplayName("toggleReaction - Không đủ quyền xem bài -> 404")
    void toggleReaction_NotViewable_ThrowsNotFound() {

        when(postAccessPolicy.requireViewablePost(viewerId, postId))
                .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.toggleReaction(postId, viewerId, ReactionType.LIKE)
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());

        verifyNoInteractions(postReactionRepository);
    }

    @Test
    @DisplayName("toggleReaction - Chưa có reaction -> tạo mới và tăng bộ đếm")
    void toggleReaction_CreateReaction_Success() {

        when(postAccessPolicy.requireViewablePost(viewerId, postId))
                .thenReturn(post);

        when(postReactionRepository.findByPostIdAndUserId(postId, viewerId))
                .thenReturn(Optional.empty());

        when(postReactionRepository.insertIfAbsent(
                postId, viewerId, ReactionType.LIKE.name()
        )).thenReturn(1);

        when(postReactionCountRepository.findByPostId(postId))
                .thenReturn(List.of());

        ReactionResponse response =
                service.toggleReaction(postId, viewerId, ReactionType.LIKE);

        assertTrue(response.isReacted());
        assertEquals(ReactionType.LIKE, response.getCurrentUserReaction());
        assertEquals(0L, response.getTotalReactions());

        verify(postReactionRepository).insertIfAbsent(
                postId, viewerId, ReactionType.LIKE.name()
        );

        verify(postReactionCountRepository).increment(
                postId, ReactionType.LIKE.name()
        );

        verify(postRepository).incrementReactionCount(postId);
    }

    // ---------------- getPostReactions ----------------

    @Test
    @DisplayName("getPostReactions - Không đủ quyền xem bài -> 404, không đọc danh sách reaction")
    void getPostReactions_NotViewable_ThrowsNotFound() {
        Pageable pageable = PageRequest.of(0, 10);

        when(postAccessPolicy.requireViewablePost(null, postId))
                .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.getPostReactions(postId, null, null, pageable)
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
        verifyNoInteractions(postReactionRepository, userRepository);
    }

    @Test
    @DisplayName("getPostReactions - Được xem bài: truyền đúng viewer và trả danh sách")
    void getPostReactions_Viewable_PassesViewerToPolicy() {
        Pageable pageable = PageRequest.of(0, 10);

        when(postAccessPolicy.requireViewablePost(viewerId, postId))
                .thenReturn(post);

        when(postReactionRepository.findByPostIdOrderByCreatedAtDesc(postId, pageable))
                .thenReturn(Page.empty(pageable));

        Page<ReactionUserResponse> result =
                service.getPostReactions(postId, viewerId, null, pageable);

        assertTrue(result.isEmpty());
        verify(postAccessPolicy).requireViewablePost(viewerId, postId);
    }
}
