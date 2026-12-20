package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.pagination.TimeIdCursor;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.file.api.MediaType;
import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.request.PostMediaRequest;
import com.socialnetwork.module.post.internal.dto.request.PostUpdateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.PostMedia;
import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.internal.entity.PostReactionCount;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.mapper.PostMapper;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostMediaRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionCountRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServiceImplTest {

    @Mock private PostRepository postRepository;
    @Mock private PostMediaRepository postMediaRepository;
    @Mock private PostReactionRepository postReactionRepository;
    @Mock private PostReactionCountRepository postReactionCountRepository;
    @Mock private FileQueryApi fileQueryApi;
    @Mock private GraphQueryApi graphQueryApi;
    @Mock private UserQueryApi userQueryApi;
    @Mock private PostMapper postMapper;
    @Mock private PostAccessPolicy postAccessPolicy;

    @InjectMocks private PostServiceImpl postService;

    private static final UUID NIL = new UUID(0L, 0L);

    private UUID authorId;
    private UUID postId;
    private Post mockPost;
    private UserSummary mockUser;

    @BeforeEach
    void setUp() {
        authorId = UUID.randomUUID();
        postId = UUID.randomUUID();
        mockPost = post(postId, authorId, Instant.parse("2026-12-01T10:00:00Z"));
        mockUser = new UserSummary(authorId, "testuser", "Test User", null);
    }

    // ============================================================
    // HELPERS
    // ============================================================

    private static Post post(UUID id, UUID author, Instant createdAt) {
        Post p = Post.builder()
                .id(id)
                .authorId(author)
                .content("Nội dung bài viết")
                .visibility(PostVisibility.PUBLIC)
                .status(PostStatus.ACTIVE)
                .reactionCount(0L)
                .commentCount(0L)
                .build();
        ReflectionTestUtils.setField(p, "createdAt", createdAt);   // field của BaseEntity
        return p;
    }

    /** Mapper trả 1 response mới cho mỗi bài (buildResponses sẽ set tiếp author/reaction). */
    private void stubMapper() {
        when(postMapper.toResponse(any(Post.class), anyList())).thenAnswer(inv ->
                PostResponse.builder().postId(inv.<Post>getArgument(0).getId()).build());
    }

    private static PostMediaRequest media(UUID fileId, MediaType type) {
        PostMediaRequest m = new PostMediaRequest();
        m.setFileId(fileId);
        m.setType(type);
        return m;
    }

    private static FileInfo fileInfo(String contentType) {
        FileInfo info = mock(FileInfo.class);
        when(info.contentType()).thenReturn(contentType);
        return info;
    }

    private static PostCreateRequest createReq(String content, List<PostMediaRequest> media) {
        PostCreateRequest r = new PostCreateRequest();
        r.setContent(content);
        r.setVisibility(PostVisibility.PUBLIC);
        r.setMediaList(media);
        return r;
    }

    private static List<Post> posts(UUID author, int n) {
        Instant base = Instant.parse("2026-12-10T00:00:00Z");
        return IntStream.range(0, n)
                .mapToObj(i -> post(UUID.randomUUID(), author, base.minusSeconds(i * 60L)))
                .toList();
    }

    // ============================================================
    // CREATE
    // ============================================================

    @Nested
    @DisplayName("createPost()")
    class CreatePostTests {

        @Test
        @DisplayName("Text + ảnh: trim nội dung, kiểm tra quyền file, lưu media theo thứ tự")
        void createPost_WithContentAndMedia_Success() {
            UUID fileId = UUID.randomUUID();
            Map<UUID, FileInfo> owned = Map.of(fileId, fileInfo("image/jpeg"));
            when(fileQueryApi.assertOwnedBy(List.of(fileId), authorId)).thenReturn(owned);
            when(postRepository.save(any(Post.class))).thenReturn(mockPost);
            stubMapper();

            PostResponse result = postService.createPost(authorId,
                    createReq("  Bài viết mới  ", List.of(media(fileId, MediaType.IMAGE))));

            assertEquals(postId, result.getPostId());
            verify(postRepository).save(argThat(p ->
                    p.getAuthorId().equals(authorId)
                            && "Bài viết mới".equals(p.getContent())
                            && p.getStatus() == PostStatus.ACTIVE));
            verify(postMediaRepository).saveAll(argThat((List<PostMedia> list) ->
                    list.size() == 1
                            && list.get(0).getFileId().equals(fileId)
                            && list.get(0).getSortOrder() == 0
                            && list.get(0).getPostId().equals(postId)));
        }

        @Test
        @DisplayName("Chỉ có text, không chọn visibility -> mặc định PUBLIC, không đụng file")
        void createPost_TextOnly_DefaultsPublic() {
            PostCreateRequest req = createReq("Chỉ có chữ", null);
            req.setVisibility(null);
            when(postRepository.save(any(Post.class))).thenReturn(mockPost);
            stubMapper();

            postService.createPost(authorId, req);

            verify(postRepository).save(argThat(p -> p.getVisibility() == PostVisibility.PUBLIC));
            verify(postMediaRepository, never()).saveAll(anyList());
            verify(fileQueryApi, never()).assertOwnedBy(any(), any());
        }

        @Test
        @DisplayName("Không có text lẫn media -> INVALID_REQUEST")
        void createPost_Empty_Throws() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.createPost(authorId, createReq("   ", List.of())));

            assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
            verifyNoInteractions(postRepository, postMediaRepository, fileQueryApi);
        }

        @Test
        @DisplayName("Quá 10 media -> INVALID_REQUEST, không gọi kiểm tra file")
        void createPost_TooManyMedia_Throws() {
            List<PostMediaRequest> eleven = IntStream.range(0, 11)
                    .mapToObj(i -> media(UUID.randomUUID(), MediaType.IMAGE)).toList();

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.createPost(authorId, createReq("x", eleven)));

            assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
            verifyNoInteractions(fileQueryApi, postRepository);
        }

        @Test
        @DisplayName("File không phải của mình -> FILE_NOT_OWNED, không lưu bài")
        void createPost_FileNotOwned_Throws() {
            UUID fileId = UUID.randomUUID();
            when(fileQueryApi.assertOwnedBy(List.of(fileId), authorId))
                    .thenThrow(new BusinessException(ErrorCode.FILE_NOT_OWNED));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.createPost(authorId, createReq("x", List.of(media(fileId, MediaType.IMAGE)))));

            assertEquals(ErrorCode.FILE_NOT_OWNED, ex.getErrorCode());
            verifyNoInteractions(postRepository, postMediaRepository);
        }

        @Test
        @DisplayName("Khai báo IMAGE nhưng file thật là video -> INVALID_REQUEST")
        void createPost_TypeMismatch_Throws() {
            UUID fileId = UUID.randomUUID();
            Map<UUID, FileInfo> owned = Map.of(fileId, fileInfo("video/mp4"));
            when(fileQueryApi.assertOwnedBy(List.of(fileId), authorId)).thenReturn(owned);

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.createPost(authorId, createReq("x", List.of(media(fileId, MediaType.IMAGE)))));

            assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
            verifyNoInteractions(postRepository);
        }
    }

    // ============================================================
    // GET BY ID (+ ghép response)
    // ============================================================

    @Nested
    @DisplayName("getPostById()")
    class GetPostByIdTests {

        @Test
        @DisplayName("Ghép tác giả, reaction của mình, top 3 cảm xúc theo số lượng giảm dần")
        void getPostById_BuildsFullResponse() {
            ReactionType[] types = ReactionType.values();
            UUID viewer = UUID.randomUUID();

            when(postAccessPolicy.requireViewablePost(viewer, postId)).thenReturn(mockPost);
            when(userQueryApi.findSummaries(List.of(authorId))).thenReturn(Map.of(authorId, mockUser));

            PostReaction mine = mock(PostReaction.class);
            when(mine.getPostId()).thenReturn(postId);
            when(mine.getType()).thenReturn(types[0]);
            when(postReactionRepository.findByUserIdAndPostIdIn(viewer, List.of(postId))).thenReturn(List.of(mine));

            // 4 loại, số lượng 1 / 9 / 5 / 3 -> top 3 là types[1], types[2], types[3]
            List<PostReactionCount> counts = List.of(
                    count(types[0], 1), count(types[1], 9), count(types[2], 5), count(types[3], 3));
            when(postReactionCountRepository.findPositiveByPostIdIn(List.of(postId))).thenReturn(counts);
            stubMapper();

            PostResponse r = postService.getPostById(postId, viewer);

            assertEquals("Test User", r.getAuthor().getFullName());
            assertEquals(types[0], r.getCurrentUserReaction());
            assertEquals(List.of(types[1], types[2], types[3]), r.getTopReactions());
        }

        @Test
        @DisplayName("Không xem được / không tồn tại -> lỗi từ policy, không đọc thêm gì")
        void getPostById_NotViewable_Throws() {
            UUID stranger = UUID.randomUUID();
            when(postAccessPolicy.requireViewablePost(stranger, postId))
                    .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.getPostById(postId, stranger));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
            verifyNoInteractions(postMediaRepository, postMapper, postReactionRepository);
        }

        @Test
        @DisplayName("Khách chưa đăng nhập -> không truy vấn reaction của 'mình'")
        void getPostById_Anonymous_NoMyReaction() {
            when(postAccessPolicy.requireViewablePost(null, postId)).thenReturn(mockPost);
            stubMapper();

            PostResponse r = postService.getPostById(postId, null);

            assertNull(r.getCurrentUserReaction());
            verifyNoInteractions(postReactionRepository);
        }

        private PostReactionCount count(ReactionType type, long n) {
            PostReactionCount c = mock(PostReactionCount.class, RETURNS_DEEP_STUBS);
            when(c.getId().getPostId()).thenReturn(postId);
            when(c.getId().getType()).thenReturn(type);
            when(c.getReactionCount()).thenReturn(n);
            return c;
        }
    }

    // ============================================================
    // FEED (cursor)
    // ============================================================

    @Nested
    @DisplayName("getFeed()")
    class GetFeedTests {

        private final UUID me = UUID.randomUUID();

        @Test
        @DisplayName("Loại người bị chặn; người vừa là bạn vừa được follow chỉ tính là bạn")
        void getFeed_FiltersBlockedAndDedupes() {
            UUID friend = UUID.randomUUID();
            UUID followed = UUID.randomUUID();
            UUID blocked = UUID.randomUUID();

            when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of(blocked));
            when(graphQueryApi.findFriendIds(me)).thenReturn(List.of(friend, blocked));
            when(graphQueryApi.findFollowingIds(me)).thenReturn(List.of(friend, followed, blocked));

            postService.getFeed(me, null, 10);

            verify(postRepository).findFeedPage(
                    eq(PostStatus.ACTIVE), eq(me),
                    eq(List.of(friend)), eq(EnumSet.of(PostVisibility.PUBLIC, PostVisibility.FRIENDS)),
                    eq(List.of(followed)), eq(PostVisibility.PUBLIC),
                    eq(Set.of(blocked)),
                    any(), any(),
                    eq(PageRequest.of(0, 11)));
        }

        @Test
        @DisplayName("Danh sách rỗng được thay bằng UUID nil (tránh 'IN ()' lỗi SQL)")
        void getFeed_EmptyListsUseNil() {
            when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
            when(graphQueryApi.findFriendIds(me)).thenReturn(List.of());
            when(graphQueryApi.findFollowingIds(me)).thenReturn(List.of());

            CursorPage<PostResponse> page = postService.getFeed(me, null, 10);

            assertTrue(page.items().isEmpty());
            assertFalse(page.hasNext());
            assertNull(page.nextCursor());
            verify(postRepository).findFeedPage(
                    any(), any(),
                    eq(List.of(NIL)), any(),
                    eq(List.of(NIL)), any(),
                    eq(List.of(NIL)),
                    any(), any(), any());
            verifyNoInteractions(postMediaRepository, userQueryApi, postMapper);
        }

        @Test
        @DisplayName("Còn trang sau: trả đúng size, nextCursor = (createdAt, id) của bài cuối")
        void getFeed_HasNext_BuildsCursor() {
            givenNoGraph();
            List<Post> rows = posts(me, 3);                 // size 2 + 1 dư
            when(postRepository.findFeedPage(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(rows);
            stubMapper();

            CursorPage<PostResponse> page = postService.getFeed(me, null, 2);

            assertEquals(2, page.items().size());
            assertTrue(page.hasNext());
            Post last = rows.get(1);
            assertEquals(TimeIdCursor.encode(last.getCreatedAt(), last.getId()), page.nextCursor());
        }

        @Test
        @DisplayName("Trang cuối: hasNext=false, nextCursor=null")
        void getFeed_LastPage() {
            givenNoGraph();
            when(postRepository.findFeedPage(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(posts(me, 2));
            stubMapper();

            CursorPage<PostResponse> page = postService.getFeed(me, null, 2);

            assertEquals(2, page.items().size());
            assertFalse(page.hasNext());
            assertNull(page.nextCursor());
        }

        @Test
        @DisplayName("Cursor được giải mã và truyền xuống query")
        void getFeed_DecodesCursor() {
            givenNoGraph();
            Instant t = Instant.parse("2026-12-05T08:30:00Z");
            UUID id = UUID.randomUUID();

            postService.getFeed(me, TimeIdCursor.encode(t, id), 10);

            verify(postRepository).findFeedPage(any(), any(), any(), any(), any(), any(), any(),
                    eq(t), eq(id), any());
        }

        @Test
        @DisplayName("size bị chặn trong 1..50 (lấy dư 1)")
        void getFeed_ClampsSize() {
            givenNoGraph();

            postService.getFeed(me, null, 999);

            verify(postRepository).findFeedPage(any(), any(), any(), any(), any(), any(), any(), any(), any(),
                    eq(PageRequest.of(0, 51)));
        }

        private void givenNoGraph() {
            when(graphQueryApi.findBlockedUserIds(me)).thenReturn(Set.of());
            when(graphQueryApi.findFriendIds(me)).thenReturn(List.of());
            when(graphQueryApi.findFollowingIds(me)).thenReturn(List.of());
        }
    }

    // ============================================================
    // USER POSTS (cursor)
    // ============================================================

    @Nested
    @DisplayName("getUserPosts()")
    class GetUserPostsTests {

        @Test
        @DisplayName("Không có mức nào được xem (bị chặn) -> rỗng, không query bài")
        void getUserPosts_NoLevels_EmptyWithoutQuery() {
            UUID viewer = UUID.randomUUID();
            when(postAccessPolicy.visibleLevels(viewer, authorId)).thenReturn(EnumSet.noneOf(PostVisibility.class));

            CursorPage<PostResponse> page = postService.getUserPosts(authorId, viewer, null, 10);

            assertTrue(page.items().isEmpty());
            assertFalse(page.hasNext());
            verifyNoInteractions(postRepository);
        }

        @Test
        @DisplayName("Người lạ chỉ truy vấn mức PUBLIC")
        void getUserPosts_Stranger_PublicOnly() {
            UUID stranger = UUID.randomUUID();
            Set<PostVisibility> publicOnly = EnumSet.of(PostVisibility.PUBLIC);
            when(postAccessPolicy.visibleLevels(stranger, authorId)).thenReturn(publicOnly);
            when(postRepository.findUserPostsPage(eq(authorId), eq(PostStatus.ACTIVE), eq(publicOnly),
                    any(), any(), eq(PageRequest.of(0, 11))))
                    .thenReturn(List.of(mockPost));
            stubMapper();

            CursorPage<PostResponse> page = postService.getUserPosts(authorId, stranger, null, 10);

            assertEquals(1, page.items().size());
            assertEquals(postId, page.items().get(0).getPostId());
            assertFalse(page.hasNext());
        }
    }

    // ============================================================
    // UPDATE
    // ============================================================

    @Nested
    @DisplayName("updatePost()")
    class UpdatePostTests {

        private PostUpdateRequest req(String content, List<PostMediaRequest> media) {
            PostUpdateRequest r = new PostUpdateRequest();
            r.setContent(content);
            r.setVisibility(PostVisibility.FRIENDS);
            r.setMediaList(media);
            return r;
        }

        @Test
        @DisplayName("Giữ A, bỏ B, thêm C -> xoá B, lưu [A(0), C(1)], đổi visibility")
        void updatePost_DiffsMedia() {
            UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
            PostMedia ma = PostMedia.builder().id(UUID.randomUUID()).postId(postId).fileId(a).sortOrder(0).build();
            PostMedia mb = PostMedia.builder().id(UUID.randomUUID()).postId(postId).fileId(b).sortOrder(1).build();

            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));
            Map<UUID, FileInfo> owned = Map.of(a, fileInfo("image/png"), c, fileInfo("image/png"));
            when(fileQueryApi.assertOwnedBy(List.of(a, c), authorId)).thenReturn(owned);
            when(postMediaRepository.findByPostIdOrderBySortOrderAsc(postId)).thenReturn(List.of(ma, mb));
            stubMapper();

            postService.updatePost(postId, authorId,
                    req(" Sửa ", List.of(media(a, MediaType.IMAGE), media(c, MediaType.IMAGE))));

            assertEquals("Sửa", mockPost.getContent());
            assertEquals(PostVisibility.FRIENDS, mockPost.getVisibility());
            verify(postMediaRepository).deleteAll(List.of(mb));
            verify(postMediaRepository).saveAll(argThat((List<PostMedia> list) ->
                    list.size() == 2
                            && list.get(0) == ma && list.get(0).getSortOrder() == 0
                            && list.get(1).getFileId().equals(c) && list.get(1).getSortOrder() == 1));
        }

        @Test
        @DisplayName("Người khác sửa -> FORBIDDEN")
        void updatePost_NotAuthor_Forbidden() {
            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.updatePost(postId, UUID.randomUUID(), req("x", List.of())));

            assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
            verifyNoInteractions(postMediaRepository, fileQueryApi);
        }

        @Test
        @DisplayName("Bài đã xoá -> RESOURCE_NOT_FOUND")
        void updatePost_Deleted_NotFound() {
            mockPost.setStatus(PostStatus.DELETED);
            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.updatePost(postId, authorId, req("x", List.of())));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
        }
    }

    // ============================================================
    // DELETE
    // ============================================================

    @Nested
    @DisplayName("deletePost()")
    class DeletePostTests {

        @Test
        @DisplayName("Chính chủ xoá -> status DELETED")
        void deletePost_ByAuthor_Success() {
            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));

            postService.deletePost(postId, authorId);

            assertEquals(PostStatus.DELETED, mockPost.getStatus());
        }

        @Test
        @DisplayName("Người khác xoá -> FORBIDDEN, không đổi status")
        void deletePost_ByOther_Forbidden() {
            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.deletePost(postId, UUID.randomUUID()));

            assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
            assertEquals(PostStatus.ACTIVE, mockPost.getStatus());
        }

        @Test
        @DisplayName("Bài đã xoá -> RESOURCE_NOT_FOUND")
        void deletePost_AlreadyDeleted() {
            mockPost.setStatus(PostStatus.DELETED);
            when(postRepository.findById(postId)).thenReturn(Optional.of(mockPost));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.deletePost(postId, authorId));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
        }

        @Test
        @DisplayName("Không tìm thấy -> RESOURCE_NOT_FOUND")
        void deletePost_NotFound() {
            when(postRepository.findById(postId)).thenReturn(Optional.empty());

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> postService.deletePost(postId, authorId));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getErrorCode());
        }
    }
}