package com.socialnetwork.module.profile.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.profile.internal.dto.ProfileResponse;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import com.socialnetwork.module.relationship.api.SocialStats;
import com.socialnetwork.module.user.api.UserProfileView;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock
    private UserQueryApi userQueryApi;

    @Mock
    private GraphQueryApi graphQueryApi;

    @Mock
    private PostQueryApi postQueryApi;

    @Mock
    private FileQueryApi fileQueryApi;

    @InjectMocks
    private ProfileServiceImpl profileService;

    private UUID viewerId;
    private UUID targetId;
    private UUID avatarId;
    private UUID coverId;

    @BeforeEach
    void setUp() {
        viewerId = UUID.randomUUID();
        targetId = UUID.randomUUID();
        avatarId = UUID.randomUUID();
        coverId = UUID.randomUUID();
    }

    private UserProfileView view(UUID id, UserStatus status) {
        return new UserProfileView(
                id, "bao", status, "Nguyễn Bảo",
                avatarId, coverId,
                "Bio", "https://bao.dev", "HCM",
                LocalDate.of(2004, 5, 20));
    }

    /** Stub đủ dữ liệu cho một lần gọi thành công. */
    private void stubStatsAndFiles(UUID ownerId, UUID viewer, long posts) {
        when(graphQueryApi.getSocialStats(ownerId)).thenReturn(new SocialStats(12, 34, 5));
        when(postQueryApi.countVisiblePosts(viewer, ownerId)).thenReturn(posts);
        when(fileQueryApi.urlOf(avatarId)).thenReturn("/api/files/" + avatarId);
        when(fileQueryApi.urlOf(coverId)).thenReturn("/api/files/" + coverId);
    }

    // =========================================================
    // SELF
    // =========================================================

    @Nested
    @DisplayName("Xem hồ sơ của chính mình")
    class SelfTests {

        @Test
        @DisplayName("Trả đủ avatar, cover, số bạn bè, follower, following, bài viết trong 1 lần gọi")
        void self_ReturnsEverything() {
            when(userQueryApi.findProfile(viewerId)).thenReturn(Optional.of(view(viewerId, UserStatus.ACTIVE)));
            stubStatsAndFiles(viewerId, viewerId, 8);

            ProfileResponse res = profileService.getProfile(viewerId, viewerId);

            assertEquals(viewerId, res.getUserId());
            assertEquals("bao", res.getUsername());
            assertEquals("Nguyễn Bảo", res.getFullName());
            assertEquals("/api/files/" + avatarId, res.getAvatarUrl());
            assertEquals("/api/files/" + coverId, res.getCoverUrl());
            assertEquals("Bio", res.getBio());
            assertEquals("https://bao.dev", res.getWebsite());
            assertEquals("HCM", res.getLocation());
            assertEquals(12, res.getFriendCount());
            assertEquals(34, res.getFollowerCount());
            assertEquals(5, res.getFollowingCount());
            assertEquals(8, res.getPostCount());
            assertTrue(res.isSelf());
        }

        @Test
        @DisplayName("Có birthDate, không có relationshipStatus, không tra quan hệ")
        void self_HasBirthDate_NoRelationship() {
            when(userQueryApi.findProfile(viewerId)).thenReturn(Optional.of(view(viewerId, UserStatus.ACTIVE)));
            stubStatsAndFiles(viewerId, viewerId, 0);

            ProfileResponse res = profileService.getProfile(viewerId, viewerId);

            assertEquals(LocalDate.of(2004, 5, 20), res.getBirthDate());
            assertNull(res.getRelationshipStatus());
            verify(graphQueryApi, never()).getRelationshipStatus(any(), any());
        }

        @Test
        @DisplayName("Tài khoản của mình chưa ACTIVE vẫn xem được hồ sơ của mình")
        void self_NotActive_StillVisible() {
            when(userQueryApi.findProfile(viewerId)).thenReturn(Optional.of(view(viewerId, UserStatus.INACTIVE)));
            stubStatsAndFiles(viewerId, viewerId, 0);

            assertTrue(profileService.getProfile(viewerId, viewerId).isSelf());
        }

        @Test
        @DisplayName("Chưa có avatar/cover - URL null")
        void noAvatarOrCover_NullUrls() {
            UserProfileView noImages = new UserProfileView(
                    viewerId, "bao", UserStatus.ACTIVE, "Bảo", null, null, null, null, null, null);
            when(userQueryApi.findProfile(viewerId)).thenReturn(Optional.of(noImages));
            when(graphQueryApi.getSocialStats(viewerId)).thenReturn(new SocialStats(0, 0, 0));
            when(postQueryApi.countVisiblePosts(viewerId, viewerId)).thenReturn(0L);
            when(fileQueryApi.urlOf(null)).thenReturn(null);

            ProfileResponse res = profileService.getProfile(viewerId, viewerId);

            assertNull(res.getAvatarUrl());
            assertNull(res.getCoverUrl());
            assertEquals(0, res.getFriendCount());
        }
    }

    // =========================================================
    // OTHER USER
    // =========================================================

    @Nested
    @DisplayName("Xem hồ sơ người khác")
    class OtherUserTests {

        @Test
        @DisplayName("Ẩn birthDate, có relationshipStatus, đếm bài theo quyền của người xem")
        void other_HidesBirthDate_HasRelationship() {
            when(userQueryApi.findProfile(targetId)).thenReturn(Optional.of(view(targetId, UserStatus.ACTIVE)));
            when(graphQueryApi.getRelationshipStatus(viewerId, targetId)).thenReturn(RelationshipStatus.FRIENDS);
            stubStatsAndFiles(targetId, viewerId, 3);

            ProfileResponse res = profileService.getProfile(viewerId, targetId);

            assertFalse(res.isSelf());
            assertNull(res.getBirthDate());
            assertEquals(RelationshipStatus.FRIENDS, res.getRelationshipStatus());
            assertEquals(3, res.getPostCount());
            assertEquals(12, res.getFriendCount());
            assertEquals("/api/files/" + avatarId, res.getAvatarUrl());

            // Số bài phải tính theo người xem, không phải theo chủ hồ sơ
            verify(postQueryApi).countVisiblePosts(viewerId, targetId);
            // Thống kê là của chủ hồ sơ
            verify(graphQueryApi).getSocialStats(targetId);
        }

        @ParameterizedTest
        @EnumSource(value = RelationshipStatus.class, names = {"BLOCKING", "BLOCKED_BY"})
        @DisplayName("Có chặn nhau - RESOURCE_NOT_FOUND, không lộ thống kê")
        void blocked_NotFound(RelationshipStatus status) {
            when(userQueryApi.findProfile(targetId)).thenReturn(Optional.of(view(targetId, UserStatus.ACTIVE)));
            when(graphQueryApi.getRelationshipStatus(viewerId, targetId)).thenReturn(status);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> profileService.getProfile(viewerId, targetId));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
            verify(graphQueryApi, never()).getSocialStats(any());
            verifyNoInteractions(postQueryApi, fileQueryApi);
        }

        @ParameterizedTest
        @EnumSource(value = UserStatus.class, names = {"INACTIVE", "BANNED"})
        @DisplayName("Chủ hồ sơ không ACTIVE - RESOURCE_NOT_FOUND")
        void targetNotActive_NotFound(UserStatus status) {
            when(userQueryApi.findProfile(targetId)).thenReturn(Optional.of(view(targetId, status)));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> profileService.getProfile(viewerId, targetId));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
            verifyNoInteractions(graphQueryApi, postQueryApi, fileQueryApi);
        }

        @Test
        @DisplayName("User không tồn tại - RESOURCE_NOT_FOUND")
        void userNotFound() {
            when(userQueryApi.findProfile(targetId)).thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> profileService.getProfile(viewerId, targetId));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
            verifyNoInteractions(graphQueryApi, postQueryApi, fileQueryApi);
        }

        @ParameterizedTest
        @EnumSource(value = RelationshipStatus.class,
                names = {"NONE", "REQUEST_SENT", "REQUEST_RECEIVED", "FOLLOWING", "FOLLOWED_BY", "FOLLOWING_EACH_OTHER"})
        @DisplayName("Các quan hệ không chặn - trả về đúng trạng thái cho client vẽ nút")
        void nonBlockingRelationships_Returned(RelationshipStatus status) {
            when(userQueryApi.findProfile(targetId)).thenReturn(Optional.of(view(targetId, UserStatus.ACTIVE)));
            when(graphQueryApi.getRelationshipStatus(viewerId, targetId)).thenReturn(status);
            stubStatsAndFiles(targetId, viewerId, 1);

            assertEquals(status, profileService.getProfile(viewerId, targetId).getRelationshipStatus());
        }
    }
}
