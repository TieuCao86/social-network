package com.socialnetwork.module.comment.internal.cleanup;

import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import com.socialnetwork.module.comment.internal.repository.CommentMediaRepository;
import com.socialnetwork.module.comment.internal.repository.CommentRepository;
import com.socialnetwork.module.post.api.PostCounterApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentDataCleanerTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private CommentMediaRepository commentMediaRepository;

    @Mock
    private PostCounterApi postCounterApi;

    @InjectMocks
    private CommentDataCleaner cleaner;

    private static CommentRepository.PostCountView row(UUID postId, long total) {
        return new CommentRepository.PostCountView() {
            @Override
            public UUID getPostId() {
                return postId;
            }

            @Override
            public Long getTotal() {
                return total;
            }
        };
    }

    private static boolean sameIds(Collection<UUID> actual, UUID... expected) {
        return actual != null && Set.copyOf(actual).equals(Set.of(expected));
    }

    @Test
    @DisplayName("purgeByUser - Xoá comment của user kèm reply mọi cấp, trừ đúng comment_count")
    void purgeByUser_DeletesDescendantsAndDecreasesCount() {
        UUID userId = UUID.randomUUID();
        UUID postId = UUID.randomUUID();
        UUID own = UUID.randomUUID();      // comment của user
        UUID reply = UUID.randomUUID();    // reply của người khác vào comment đó
        UUID nested = UUID.randomUUID();   // reply cấp 2

        when(commentRepository.findIdsByUserId(userId)).thenReturn(List.of(own));
        when(commentRepository.findIdsByParentIdIn(List.of(own))).thenReturn(List.of(reply));
        when(commentRepository.findIdsByParentIdIn(List.of(reply))).thenReturn(List.of(nested));
        when(commentRepository.findIdsByParentIdIn(List.of(nested))).thenReturn(List.of());
        when(commentRepository.countByPostAmongIds(any(), eq(CommentStatus.ACTIVE)))
                .thenReturn(List.of(row(postId, 3)));

        cleaner.purgeByUser(userId);

        verify(commentMediaRepository).deleteAllByCommentIdIn(argThat(ids -> sameIds(ids, own, reply, nested)));
        verify(commentRepository).deleteAllByIdIn(argThat(ids -> sameIds(ids, own, reply, nested)));
        verify(postCounterApi).decreaseCommentCount(postId, 3L);
    }

    @Test
    @DisplayName("purgeByUser - User không có comment: không xoá, không đụng bộ đếm")
    void purgeByUser_NoComments() {
        UUID userId = UUID.randomUUID();
        when(commentRepository.findIdsByUserId(userId)).thenReturn(List.of());

        cleaner.purgeByUser(userId);

        verify(commentRepository, never()).deleteAllByIdIn(any());
        verifyNoInteractions(commentMediaRepository, postCounterApi);
    }

    @Test
    @DisplayName("purgeByPosts - Xoá comment của các bài bị xoá, không sửa bộ đếm")
    void purgeByPosts_DeletesComments() {
        UUID postId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();
        when(commentRepository.findIdsByPostIdIn(List.of(postId))).thenReturn(List.of(commentId));

        cleaner.purgeByPosts(List.of(postId));

        verify(commentMediaRepository).deleteAllByCommentIdIn(List.of(commentId));
        verify(commentRepository).deleteAllByIdIn(List.of(commentId));
        verifyNoInteractions(postCounterApi);
    }
}
