package com.socialnetwork.module.story.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.story.internal.dto.request.StoryCreateRequest;
import com.socialnetwork.module.story.internal.dto.response.StoryGroupResponse;
import com.socialnetwork.module.story.internal.entity.Story;
import com.socialnetwork.module.story.internal.entity.StoryMediaType;
import com.socialnetwork.module.story.internal.entity.StoryView;
import com.socialnetwork.module.story.internal.repository.StoryRepository;
import com.socialnetwork.module.story.internal.repository.StoryViewRepository;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoryServiceImplTest {

    @Mock StoryRepository storyRepository;
    @Mock StoryViewRepository viewRepository;
    @Mock GraphQueryApi graphQueryApi;
    @Mock UserQueryApi userQueryApi;
    @Mock FileQueryApi fileQueryApi;

    @InjectMocks StoryServiceImpl service;

    private final UUID me = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();

    private Story story(UUID author, Instant createdAt) {
        Story s = Story.builder().authorId(author).caption("hi").background("teal")
                .expiresAt(createdAt.plus(Duration.ofHours(24))).build();
        s.setId(UUID.randomUUID());
        s.setCreatedAt(createdAt);
        return s;
    }

    @Test
    void create_textStoryExpiresIn24h() {
        when(storyRepository.countByAuthorIdAndExpiresAtAfter(eq(me), any())).thenReturn(0L);
        when(storyRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var res = service.create(me, new StoryCreateRequest(null, null, "  Xin chào  ", null));

        assertThat(res.caption()).isEqualTo("Xin chào");
        assertThat(res.background()).isEqualTo("teal");
        assertThat(Duration.between(Instant.now(), res.expiresAt())).isBetween(Duration.ofHours(23), Duration.ofHours(24));
    }

    @Test
    void create_rejectsEmptyStory() {
        assertThatThrownBy(() -> service.create(me, new StoryCreateRequest(null, null, "   ", null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.STORY_EMPTY);
    }

    @Test
    void create_rejectsWrongMediaType() {
        UUID fileId = UUID.randomUUID();
        when(fileQueryApi.assertOwnedBy(List.of(fileId), me))
                .thenReturn(Map.of(fileId, new FileInfo(fileId, "video/mp4", 10, me, "/f")));

        assertThatThrownBy(() -> service.create(me, new StoryCreateRequest(fileId, StoryMediaType.IMAGE, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(storyRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_limitsActiveStories() {
        when(storyRepository.countByAuthorIdAndExpiresAtAfter(eq(me), any())).thenReturn((long) StoryServiceImpl.MAX_ACTIVE);

        assertThatThrownBy(() -> service.create(me, new StoryCreateRequest(null, null, "hi", null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
    }

    @Test
    void feed_putsMeFirstThenUnseenAndExcludesBlocked() {
        UUID blocked = UUID.randomUUID();
        Instant t = Instant.now().minus(Duration.ofHours(1));
        Story mine = story(me, t);
        Story fromFriend = story(friend, t.plusSeconds(60));

        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of(blocked));
        when(graphQueryApi.findFriendIds(me)).thenReturn(List.of(friend, blocked));
        when(graphQueryApi.findFollowingIds(me)).thenReturn(List.of());
        when(storyRepository.findActiveByAuthors(argThat(ids -> !ids.contains(blocked) && ids.contains(me)), any()))
                .thenReturn(List.of(mine, fromFriend));
        when(viewRepository.findViewedStoryIds(eq(me), anyCollection())).thenReturn(List.of());
        when(viewRepository.countViews(anyCollection(), eq(me))).thenReturn(List.<Object[]>of(new Object[]{mine.getId(), 3L}));
        when(userQueryApi.findSummaries(any())).thenReturn(Map.of(
                me, new UserSummary(me, "me", "Me", null),
                friend, new UserSummary(friend, "f", "Friend", null)));

        List<StoryGroupResponse> feed = service.getFeed(me);

        assertThat(feed).hasSize(2);
        assertThat(feed.get(0).author().userId()).isEqualTo(me);
        assertThat(feed.get(0).stories().get(0).viewCount()).isEqualTo(3L);
        assertThat(feed.get(0).hasUnseen()).isFalse();
        assertThat(feed.get(1).hasUnseen()).isTrue();
        assertThat(feed.get(1).stories().get(0).viewCount()).isNull();
    }

    @Test
    void markViewed_rejectsStrangerStory() {
        Story s = story(stranger, Instant.now());
        when(storyRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(graphQueryApi.findFriendIds(me)).thenReturn(List.of());
        when(graphQueryApi.findFollowingIds(me)).thenReturn(List.of());

        assertThatThrownBy(() -> service.markViewed(me, s.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void markViewed_savesOnce() {
        Story s = story(friend, Instant.now());
        when(storyRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
        when(graphQueryApi.findFriendIds(me)).thenReturn(List.of(friend));
        when(viewRepository.existsById(any())).thenReturn(false);

        service.markViewed(me, s.getId());

        verify(viewRepository).save(argThat((StoryView v) -> v.getId().getViewerId().equals(me)));
    }

    @Test
    void delete_onlyAuthor() {
        Story s = story(friend, Instant.now());
        when(storyRepository.findById(s.getId())).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> service.delete(me, s.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
        verify(storyRepository, never()).delete(any());
    }
}
