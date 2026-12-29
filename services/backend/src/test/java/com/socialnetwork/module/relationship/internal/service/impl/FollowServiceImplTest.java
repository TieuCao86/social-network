package com.socialnetwork.module.relationship.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.relationship.api.event.UserFollowed;
import com.socialnetwork.module.relationship.internal.dto.response.FollowResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import com.socialnetwork.module.relationship.internal.entity.Follow;
import com.socialnetwork.module.relationship.internal.mapper.FollowMapper;
import com.socialnetwork.module.relationship.internal.repository.FollowRepository;
import com.socialnetwork.module.relationship.internal.util.BlockGuard;
import com.socialnetwork.module.relationship.internal.util.UserCardAssembler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.socialnetwork.module.relationship.internal.cache.GraphCache;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FollowServiceImplTest {

    @Mock private FollowRepository followRepository;
    @Mock private FollowMapper followMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private BlockGuard blockGuard;
    @Mock private UserCardAssembler cards;
    @Mock private GraphCache graphCache;

    @InjectMocks private FollowServiceImpl followService;

    private UUID currentUserId;
    private UUID targetUserId;
    private Follow sampleFollow;
    private FollowResponse sampleResponse;
    private UserCardResponse targetCard;
    private final Pageable pageable = PageRequest.of(0, 10);

    @BeforeEach
    void setUp() {
        currentUserId = UUID.randomUUID();
        targetUserId = UUID.randomUUID();

        sampleFollow = Follow.builder()
                .id(UUID.randomUUID())
                .followerId(currentUserId)
                .followingId(targetUserId)
                .build();

        sampleResponse = FollowResponse.builder().followId(sampleFollow.getId()).build();

        targetCard = UserCardResponse.builder()
                .userId(targetUserId)
                .username("target")
                .fullName("Target User")
                .mutualFriendCount(2)
                .build();
    }

    // ============================================================
    // 1. FOLLOW
    // ============================================================

    @Nested
    @DisplayName("follow()")
    class FollowTests {

        @Test
        @DisplayName("Follow thành công, phát UserFollowed")
        void follow_Success() {
            when(followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId)).thenReturn(false);
            when(followRepository.save(any(Follow.class))).thenReturn(sampleFollow);
            when(followMapper.toResponse(sampleFollow)).thenReturn(sampleResponse);

            FollowResponse result = followService.follow(currentUserId, targetUserId);

            assertEquals(sampleResponse.getFollowId(), result.getFollowId());
            verify(blockGuard).ensureNotBlocked(currentUserId, targetUserId);
            verify(followRepository).save(any(Follow.class));

            ArgumentCaptor<UserFollowed> event = ArgumentCaptor.forClass(UserFollowed.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertEquals(currentUserId, event.getValue().followerId());
            assertEquals(targetUserId, event.getValue().followingId());
        }

        @Test
        @DisplayName("Không được tự follow chính mình")
        void follow_Self_ThrowsException() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> followService.follow(currentUserId, currentUserId));

            assertEquals(ErrorCode.CANNOT_FOLLOW_SELF, ex.getErrorCode());
            verifyNoInteractions(followRepository, followMapper, blockGuard);
        }

        @Test
        @DisplayName("Đang bị chặn (bất kỳ chiều) -> lỗi, không lưu")
        void follow_Blocked_ThrowsException() {
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_USER))
                    .when(blockGuard).ensureNotBlocked(currentUserId, targetUserId);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> followService.follow(currentUserId, targetUserId));

            assertEquals(ErrorCode.BLOCKED_BY_USER, ex.getErrorCode());
            verifyNoInteractions(followRepository, followMapper, eventPublisher);
        }

        @Test
        @DisplayName("Đã follow trước đó")
        void follow_AlreadyFollowing_ThrowsException() {
            when(followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId)).thenReturn(true);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> followService.follow(currentUserId, targetUserId));

            assertEquals(ErrorCode.ALREADY_FOLLOWING, ex.getErrorCode());
            verify(followRepository, never()).save(any());
            verifyNoInteractions(followMapper, eventPublisher);
        }
    }

    // ============================================================
    // 2. UNFOLLOW
    // ============================================================

    @Nested
    @DisplayName("unfollow()")
    class UnfollowTests {

        @Test
        @DisplayName("Unfollow thành công")
        void unfollow_Success() {
            when(followRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId))
                    .thenReturn(Optional.of(sampleFollow));

            assertDoesNotThrow(() -> followService.unfollow(currentUserId, targetUserId));
            verify(followRepository).delete(sampleFollow);
        }

        @Test
        @DisplayName("Không được tự unfollow chính mình")
        void unfollow_Self_ThrowsException() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> followService.unfollow(currentUserId, currentUserId));

            assertEquals(ErrorCode.CANNOT_FOLLOW_SELF, ex.getErrorCode());
            verifyNoInteractions(followRepository);
        }

        @Test
        @DisplayName("Chưa follow người dùng")
        void unfollow_NotFollowing_ThrowsException() {
            when(followRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId))
                    .thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> followService.unfollow(currentUserId, targetUserId));

            assertEquals(ErrorCode.NOT_FOLLOWING, ex.getErrorCode());
            verify(followRepository, never()).delete(any());
        }
    }

    // ============================================================
    // 3. IS FOLLOWING
    // ============================================================

    @Nested
    @DisplayName("isFollowing()")
    class IsFollowingTests {

        @Test
        @DisplayName("Đang follow -> true")
        void isFollowing_True() {
            when(followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId)).thenReturn(true);
            assertTrue(followService.isFollowing(currentUserId, targetUserId));
        }

        @Test
        @DisplayName("Không follow -> false")
        void isFollowing_False() {
            when(followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId)).thenReturn(false);
            assertFalse(followService.isFollowing(currentUserId, targetUserId));
        }

        @Test
        @DisplayName("Kiểm tra chính mình -> false và không query DB")
        void isFollowing_Self_ReturnsFalse() {
            assertFalse(followService.isFollowing(currentUserId, currentUserId));
            verifyNoInteractions(followRepository);
        }
    }

    // ============================================================
    // 4. GET FOLLOWING (thẻ người dùng)
    // ============================================================

    @Nested
    @DisplayName("getFollowing()")
    class GetFollowingTests {

        @Test
        @DisplayName("Trả thẻ của người mình đang follow, giữ tổng số phần tử")
        void getFollowing_Success() {
            when(followRepository.findByFollowerId(currentUserId, pageable))
                    .thenReturn(new PageImpl<>(List.of(sampleFollow), pageable, 1));
            when(cards.build(eq(currentUserId), eq(List.of(targetUserId)), anyMap()))
                    .thenReturn(List.of(targetCard));

            Page<UserCardResponse> result = followService.getFollowing(currentUserId, pageable);

            assertEquals(1, result.getTotalElements());
            assertEquals(targetUserId, result.getContent().get(0).getUserId());
            assertEquals("Target User", result.getContent().get(0).getFullName());
            verifyNoInteractions(followMapper);
        }

        @Test
        @DisplayName("Không có following -> page rỗng")
        void getFollowing_Empty() {
            when(followRepository.findByFollowerId(currentUserId, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            Page<UserCardResponse> result = followService.getFollowing(currentUserId, pageable);

            assertTrue(result.isEmpty());
            assertEquals(0, result.getTotalElements());
        }
    }

    // ============================================================
    // 5. GET FOLLOWERS (thẻ người dùng)
    // ============================================================

    @Nested
    @DisplayName("getFollowers()")
    class GetFollowersTests {

        @Test
        @DisplayName("Lấy id của follower (không phải following) để dựng thẻ")
        void getFollowers_Success() {
            UUID followerId = UUID.randomUUID();
            Follow incoming = Follow.builder()
                    .id(UUID.randomUUID())
                    .followerId(followerId)
                    .followingId(currentUserId)
                    .build();
            UserCardResponse followerCard = UserCardResponse.builder().userId(followerId).username("fan").build();

            when(followRepository.findByFollowingId(currentUserId, pageable))
                    .thenReturn(new PageImpl<>(List.of(incoming), pageable, 1));
            when(cards.build(eq(currentUserId), eq(List.of(followerId)), anyMap()))
                    .thenReturn(List.of(followerCard));

            Page<UserCardResponse> result = followService.getFollowers(currentUserId, pageable);

            assertEquals(1, result.getTotalElements());
            assertEquals(followerId, result.getContent().get(0).getUserId());
        }

        @Test
        @DisplayName("Không có followers -> page rỗng")
        void getFollowers_Empty() {
            when(followRepository.findByFollowingId(currentUserId, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            Page<UserCardResponse> result = followService.getFollowers(currentUserId, pageable);

            assertTrue(result.isEmpty());
            assertEquals(0, result.getTotalElements());
        }
    }

    // ============================================================
    // 6–7. COUNT
    // ============================================================

    @Nested
    @DisplayName("count()")
    class CountTests {

        @Test
        void countFollowing() {
            when(followRepository.countByFollowerId(currentUserId)).thenReturn(15L);
            assertEquals(15L, followService.countFollowing(currentUserId));
        }

        @Test
        void countFollowers() {
            when(followRepository.countByFollowingId(currentUserId)).thenReturn(25L);
            assertEquals(25L, followService.countFollowers(currentUserId));
        }
    }
}