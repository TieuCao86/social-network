package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.SavedPost;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.post.internal.repository.PostSearchRepository;
import com.socialnetwork.module.post.internal.repository.SavedPostRepository;
import com.socialnetwork.module.post.internal.service.PostService;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostLibraryServiceImplTest {

    @Mock SavedPostRepository savedPostRepository;
    @Mock PostSearchRepository postSearchRepository;
    @Mock PostRepository postRepository;
    @Mock PostAccessPolicy postAccessPolicy;
    @Mock GraphQueryApi graphQueryApi;
    @Mock PostService postService;

    @InjectMocks PostLibraryServiceImpl service;

    private final UUID me = UUID.randomUUID();
    private final UUID postId = UUID.randomUUID();

    @Test
    void save_checksAccessAndInsertsOnce() {
        when(savedPostRepository.existsByUserIdAndPostId(me, postId)).thenReturn(false);

        service.save(me, postId);

        verify(postAccessPolicy).requireViewablePost(me, postId);
        verify(savedPostRepository).saveAndFlush(argThat((SavedPost s) ->
                s.getUserId().equals(me) && s.getPostId().equals(postId)));
    }

    @Test
    void save_isIdempotent() {
        when(savedPostRepository.existsByUserIdAndPostId(me, postId)).thenReturn(true);

        service.save(me, postId);

        verify(savedPostRepository, never()).saveAndFlush(any());
    }

    @Test
    void save_rejectsPostUserCannotSee() {
        when(postAccessPolicy.requireViewablePost(me, postId))
                .thenThrow(new BusinessException(com.socialnetwork.common.exception.ErrorCode.RESOURCE_NOT_FOUND));

        assertThatThrownBy(() -> service.save(me, postId)).isInstanceOf(BusinessException.class);
        verify(savedPostRepository, never()).saveAndFlush(any());
    }

    @Test
    void search_blankQueryReturnsEmptyWithoutHittingDb() {
        CursorPage<PostResponse> page = service.search(me, "  !! ", null, 10);

        assertThat(page.items()).isEmpty();
        assertThat(page.hasNext()).isFalse();
        verifyNoInteractions(postSearchRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void search_usesSentinelForEmptyListsAndReturnsOffsetCursor() {
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(graphQueryApi.findFriendIds(me)).thenReturn(List.of());
        List<Post> rows = List.of(new Post(), new Post(), new Post());
        when(postSearchRepository.search(eq("xin:* & chao:*"), eq(me), anyCollection(), anyCollection(), eq(3), eq(0)))
                .thenReturn(rows);
        when(postService.toResponses(anyList(), eq(me))).thenAnswer(inv ->
                ((List<Post>) inv.getArgument(0)).stream().map(p -> PostResponse.builder().build()).toList());

        CursorPage<PostResponse> page = service.search(me, "xin chao", null, 2);

        assertThat(page.items()).hasSize(2);
        assertThat(page.hasNext()).isTrue();
        assertThat(page.nextCursor()).isEqualTo("2");
        verify(postSearchRepository).search(any(), any(),
                argThat((Collection<UUID> c) -> c.size() == 1),
                argThat((Collection<UUID> c) -> c.size() == 1),
                anyInt(), anyInt());
    }

    @Test
    void search_rejectsBadCursor() {
        assertThatThrownBy(() -> service.search(me, "abc", "-5", 10)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(me, "abc", "xyz", 10)).isInstanceOf(BusinessException.class);
    }

    @Test
    void unsave_doesNotRequireAccess() {
        service.unsave(me, postId);

        verify(savedPostRepository).deleteByUserIdAndPostId(me, postId);
        verifyNoInteractions(postAccessPolicy);
    }
}
