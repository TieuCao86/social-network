package com.socialnetwork.module.comment.internal.listener;

import com.socialnetwork.module.comment.api.event.CommentCreated;
import com.socialnetwork.module.comment.api.event.CommentDeleted;
import com.socialnetwork.module.post.api.PostCounterApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class CommentCountListenerTest {

    @Mock
    private PostCounterApi postCounterApi;

    @InjectMocks
    private CommentCountListener listener;

    @Test
    @DisplayName("CommentCreated -> tăng comment_count của bài")
    void onCreated_Increments() {
        UUID postId = UUID.randomUUID();

        listener.on(new CommentCreated(
                UUID.randomUUID(), postId, UUID.randomUUID(), UUID.randomUUID(),
                null, null, Instant.now()));

        verify(postCounterApi).incrementCommentCount(postId);
        verifyNoMoreInteractions(postCounterApi);
    }

    @Test
    @DisplayName("CommentDeleted -> giảm comment_count của bài")
    void onDeleted_Decrements() {
        UUID postId = UUID.randomUUID();

        listener.on(new CommentDeleted(UUID.randomUUID(), postId, UUID.randomUUID(), Instant.now()));

        verify(postCounterApi).decrementCommentCount(postId);
        verifyNoMoreInteractions(postCounterApi);
    }
}
