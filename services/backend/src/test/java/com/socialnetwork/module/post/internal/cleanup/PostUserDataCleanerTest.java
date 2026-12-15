package com.socialnetwork.module.post.internal.cleanup;

import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.api.event.PostsPurged;
import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.internal.repository.PostMediaRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostUserDataCleanerTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostMediaRepository postMediaRepository;

    @Mock
    private PostReactionRepository postReactionRepository;

    @Mock
    private PostReactionCountRepository postReactionCountRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PostUserDataCleaner cleaner;

    @Test
    @DisplayName("purge - Trừ bộ đếm reaction của user, xoá bài của user và phát PostsPurged")
    void purge_Success() {
        UUID userId = UUID.randomUUID();
        UUID otherPostId = UUID.randomUUID();
        UUID ownPostId = UUID.randomUUID();

        PostReaction reaction = PostReaction.builder()
                .postId(otherPostId)
                .userId(userId)
                .type(ReactionType.LOVE)
                .build();

        when(postReactionRepository.findAllByUser(userId)).thenReturn(List.of(reaction));
        when(postRepository.findIdsByAuthorId(userId)).thenReturn(List.of(ownPostId));

        cleaner.purge(userId);

        // Reaction trên bài người khác: trừ cả bộ đếm theo loại lẫn tổng
        verify(postReactionCountRepository).decrement(otherPostId, ReactionType.LOVE);
        verify(postRepository).decrementReactionCount(otherPostId);
        verify(postReactionRepository).deleteAllByUser(userId);
        verify(postReactionRepository).deleteMediaReactionsByUser(userId);

        // Bài của user: xoá con trước, bài sau
        verify(postReactionRepository).deleteAllByPostIdIn(List.of(ownPostId));
        verify(postReactionCountRepository).deleteAllByPostIdIn(List.of(ownPostId));
        verify(postMediaRepository).deleteAllByPostIdIn(List.of(ownPostId));
        verify(postRepository).deleteAllByIdIn(List.of(ownPostId));

        ArgumentCaptor<PostsPurged> event = ArgumentCaptor.forClass(PostsPurged.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertEquals(List.of(ownPostId), event.getValue().postIds());
        assertEquals(userId, event.getValue().authorId());
    }

    @Test
    @DisplayName("purge - User không có bài viết: không phát PostsPurged")
    void purge_NoPosts() {
        UUID userId = UUID.randomUUID();
        when(postReactionRepository.findAllByUser(userId)).thenReturn(List.of());
        when(postRepository.findIdsByAuthorId(userId)).thenReturn(List.of());

        cleaner.purge(userId);

        verify(postRepository, never()).deleteAllByIdIn(any());
        verifyNoInteractions(eventPublisher);
    }
}
