package com.socialnetwork.module.post.internal.policy;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostAccessPolicyTest {

    @Mock
    private GraphQueryApi graphQueryApi;

    @Mock
    private PostRepository postRepository;

    @InjectMocks
    private PostAccessPolicy policy;

    private UUID authorId;
    private UUID viewerId;

    @BeforeEach
    void setUp() {
        authorId = UUID.randomUUID();
        viewerId = UUID.randomUUID();
    }

    private Post post(PostVisibility visibility) {
        return Post.builder()
                .id(UUID.randomUUID())
                .authorId(authorId)
                .visibility(visibility)
                .status(PostStatus.ACTIVE)
                .build();
    }

    private void relationship(FriendshipStatus status) {
        when(graphQueryApi.findFriendshipStatus(viewerId, authorId))
                .thenReturn(Optional.of(status));
    }

    // ---------------- visibleLevels ----------------

    @Test
    @DisplayName("Tác giả xem được mọi mức, không cần tra quan hệ")
    void author_SeesAllLevels() {
        assertEquals(
                EnumSet.allOf(PostVisibility.class),
                policy.visibleLevels(authorId, authorId)
        );
        verifyNoInteractions(graphQueryApi);
    }

    @Test
    @DisplayName("Khách chưa đăng nhập chỉ xem PUBLIC, không cần tra quan hệ")
    void anonymous_SeesOnlyPublic() {
        assertEquals(
                EnumSet.of(PostVisibility.PUBLIC),
                policy.visibleLevels(null, authorId)
        );
        verifyNoInteractions(graphQueryApi);
    }

    @Test
    @DisplayName("Bạn bè (ACCEPTED) xem được PUBLIC và FRIENDS")
    void friend_SeesPublicAndFriends() {
        relationship(FriendshipStatus.ACCEPTED);

        assertEquals(
                EnumSet.of(PostVisibility.PUBLIC, PostVisibility.FRIENDS),
                policy.visibleLevels(viewerId, authorId)
        );
    }

    @Test
    @DisplayName("Người lạ (chưa có quan hệ) chỉ xem PUBLIC")
    void stranger_SeesOnlyPublic() {
        when(graphQueryApi.findFriendshipStatus(viewerId, authorId))
                .thenReturn(Optional.empty());

        assertEquals(
                EnumSet.of(PostVisibility.PUBLIC),
                policy.visibleLevels(viewerId, authorId)
        );
    }

    @Test
    @DisplayName("Lời mời đang chờ (PENDING) chưa phải bạn bè")
    void pending_SeesOnlyPublic() {
        relationship(FriendshipStatus.PENDING);

        assertEquals(
                EnumSet.of(PostVisibility.PUBLIC),
                policy.visibleLevels(viewerId, authorId)
        );
    }

    @Test
    @DisplayName("Quan hệ BLOCKED -> không xem được mức nào")
    void blocked_SeesNothing() {
        relationship(FriendshipStatus.BLOCKED);

        assertTrue(policy.visibleLevels(viewerId, authorId).isEmpty());
    }

    // ---------------- canView ----------------

    @Test
    @DisplayName("canView - PUBLIC: khách và người lạ đều xem được")
    void canView_Public() {
        when(graphQueryApi.findFriendshipStatus(viewerId, authorId))
                .thenReturn(Optional.empty());

        assertTrue(policy.canView(null, post(PostVisibility.PUBLIC)));
        assertTrue(policy.canView(viewerId, post(PostVisibility.PUBLIC)));
    }

    @Test
    @DisplayName("canView - FRIENDS: bạn bè và tác giả xem được, người lạ và khách thì không")
    void canView_Friends() {
        Post friendsPost = post(PostVisibility.FRIENDS);

        assertTrue(policy.canView(authorId, friendsPost));
        assertFalse(policy.canView(null, friendsPost));

        relationship(FriendshipStatus.ACCEPTED);
        assertTrue(policy.canView(viewerId, friendsPost));

        UUID strangerId = UUID.randomUUID();
        when(graphQueryApi.findFriendshipStatus(strangerId, authorId))
                .thenReturn(Optional.empty());
        assertFalse(policy.canView(strangerId, friendsPost));
    }

    @Test
    @DisplayName("canView - PRIVATE: chỉ tác giả xem được, kể cả bạn bè")
    void canView_Private() {
        Post privatePost = post(PostVisibility.PRIVATE);

        assertTrue(policy.canView(authorId, privatePost));
        assertFalse(policy.canView(null, privatePost));

        relationship(FriendshipStatus.ACCEPTED);
        assertFalse(policy.canView(viewerId, privatePost));
    }

    @Test
    @DisplayName("canView - BLOCKED không xem được cả bài PUBLIC")
    void canView_Blocked_CannotSeePublic() {
        relationship(FriendshipStatus.BLOCKED);

        assertFalse(policy.canView(viewerId, post(PostVisibility.PUBLIC)));
    }

    @Test
    @DisplayName("canView - post null -> false")
    void canView_NullPost() {
        assertFalse(policy.canView(viewerId, null));
    }

    // ---------------- requireViewablePost ----------------

    @Test
    @DisplayName("requireViewablePost - Bài PUBLIC, khách xem được, trả về đúng bài")
    void requireViewablePost_Public_ReturnsPost() {
        Post publicPost = post(PostVisibility.PUBLIC);

        when(postRepository.findById(publicPost.getId()))
                .thenReturn(Optional.of(publicPost));

        assertSame(
                publicPost,
                policy.requireViewablePost(null, publicPost.getId())
        );
    }

    @Test
    @DisplayName("requireViewablePost - Không tồn tại -> RESOURCE_NOT_FOUND")
    void requireViewablePost_Missing_ThrowsNotFound() {
        UUID missingId = UUID.randomUUID();

        when(postRepository.findById(missingId))
                .thenReturn(Optional.empty());

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> policy.requireViewablePost(viewerId, missingId)
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("requireViewablePost - Bài đã xóa -> RESOURCE_NOT_FOUND, kể cả với tác giả")
    void requireViewablePost_Deleted_ThrowsNotFound() {
        Post deleted = post(PostVisibility.PUBLIC);
        deleted.setStatus(PostStatus.DELETED);

        when(postRepository.findById(deleted.getId()))
                .thenReturn(Optional.of(deleted));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> policy.requireViewablePost(authorId, deleted.getId())
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("requireViewablePost - Không đủ quyền xem -> cùng lỗi RESOURCE_NOT_FOUND")
    void requireViewablePost_NotAllowed_ThrowsNotFound() {
        Post privatePost = post(PostVisibility.PRIVATE);

        when(postRepository.findById(privatePost.getId()))
                .thenReturn(Optional.of(privatePost));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> policy.requireViewablePost(null, privatePost.getId())
        );

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
    }
}
