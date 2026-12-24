package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.pagination.TimeIdCursor;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.SavedPost;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.post.internal.repository.PostSearchRepository;
import com.socialnetwork.module.post.internal.repository.SavedPostRepository;
import com.socialnetwork.module.post.internal.search.PostSearchQuery;
import com.socialnetwork.module.post.internal.service.PostLibraryService;
import com.socialnetwork.module.post.internal.service.PostService;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostLibraryServiceImpl implements PostLibraryService {

    private static final int MAX_PAGE = 30;
    /** Không cho lật quá sâu: tìm kiếm chỉ cần vài trang đầu */
    private static final int MAX_OFFSET = 300;
    /** Id giả cho NOT IN / IN khi danh sách rỗng (Postgres không nhận "IN ()") */
    private static final List<UUID> NONE = List.of(new UUID(0L, 0L));

    private final SavedPostRepository savedPostRepository;
    private final PostSearchRepository postSearchRepository;
    private final PostRepository postRepository;
    private final PostAccessPolicy postAccessPolicy;
    private final GraphQueryApi graphQueryApi;
    private final PostService postService;

    // ------------------------------------------------------------------ lưu bài

    @Override
    @Transactional
    public void save(UUID me, UUID postId) {
        postAccessPolicy.requireViewablePost(me, postId);
        if (savedPostRepository.existsByUserIdAndPostId(me, postId)) {
            return; // lưu 2 lần vẫn OK (idempotent)
        }
        try {
            savedPostRepository.saveAndFlush(SavedPost.builder().userId(me).postId(postId).build());
        } catch (DataIntegrityViolationException ignored) {
            // bấm 2 lần cùng lúc: dòng kia đã lưu rồi
        }
    }

    @Override
    @Transactional
    public void unsave(UUID me, UUID postId) {
        // Không kiểm tra quyền xem: bài đã bị ẩn/xoá vẫn phải bỏ lưu được
        savedPostRepository.deleteByUserIdAndPostId(me, postId);
    }

    @Override
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> getSaved(UUID me, String cursor, int size) {
        int limit = clamp(size);
        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);

        List<SavedPost> rows = savedPostRepository.findPage(
                me, pos.createdAt(), pos.id(), PageRequest.of(0, limit + 1));
        boolean hasNext = rows.size() > limit;
        List<SavedPost> page = hasNext ? rows.subList(0, limit) : rows;

        String next = hasNext
                ? TimeIdCursor.encode(page.get(page.size() - 1).getCreatedAt(), page.get(page.size() - 1).getId())
                : null;

        Map<UUID, Post> posts = postRepository.findAllById(page.stream().map(SavedPost::getPostId).toList())
                .stream().collect(Collectors.toMap(Post::getId, Function.identity()));

        // Giữ thứ tự "lưu gần nhất trước"; bỏ bài đã xoá hoặc không còn được xem
        List<Post> visible = new ArrayList<>();
        for (SavedPost s : page) {
            Post p = posts.get(s.getPostId());
            if (p != null && p.getStatus() == PostStatus.ACTIVE && postAccessPolicy.canView(me, p)) {
                visible.add(p);
            }
        }
        return new CursorPage<>(postService.toResponses(visible, me), next, hasNext);
    }

    // ------------------------------------------------------------------ tìm bài

    @Override
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> search(UUID me, String q, String cursor, int size) {
        Optional<String> tsQuery = PostSearchQuery.toTsQuery(q);
        if (tsQuery.isEmpty()) {
            return new CursorPage<>(List.of(), null, false);
        }
        int limit = clamp(size);
        int offset = parseOffset(cursor);

        List<Post> rows = postSearchRepository.search(
                tsQuery.get(), me,
                orNone(graphQueryApi.findBlockedUserIds(me)),
                orNone(graphQueryApi.findFriendIds(me)),
                limit + 1, offset);

        boolean hasNext = rows.size() > limit && offset + limit < MAX_OFFSET;
        List<Post> page = rows.size() > limit ? rows.subList(0, limit) : rows;

        return new CursorPage<>(postService.toResponses(page, me),
                hasNext ? String.valueOf(offset + limit) : null, hasNext);
    }

    // ------------------------------------------------------------------ helpers

    private static Collection<UUID> orNone(Collection<UUID> ids) {
        return ids == null || ids.isEmpty() ? NONE : ids;
    }

    private static int parseOffset(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(cursor);
            if (v < 0 || v > MAX_OFFSET) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
    }

    private static int clamp(int size) {
        return Math.max(1, Math.min(size, MAX_PAGE));
    }
}
