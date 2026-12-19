package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.common.pagination.TimeIdCursor;
import com.socialnetwork.module.file.api.FileInfo;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.request.PostMediaRequest;
import com.socialnetwork.module.post.internal.dto.request.PostUpdateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostAuthorResponse;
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
import com.socialnetwork.module.post.internal.service.PostService;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private static final int MAX_PAGE = 50;
    private static final int MAX_MEDIA = 10;
    private static final UUID NIL = new UUID(0L, 0L);
    private static final Set<PostVisibility> FRIEND_LEVELS =
            EnumSet.of(PostVisibility.PUBLIC, PostVisibility.FRIENDS);

    private final PostRepository postRepository;
    private final PostMediaRepository postMediaRepository;
    private final PostReactionRepository postReactionRepository;
    private final PostReactionCountRepository postReactionCountRepository;
    private final FileQueryApi fileQueryApi;

    private final GraphQueryApi graphQueryApi;
    private final UserQueryApi userQueryApi;

    private final PostMapper postMapper;
    private final PostAccessPolicy postAccessPolicy;

    /** Danh sách rỗng trong "IN ()" gây lỗi SQL → thay bằng 1 id không tồn tại. */
    private static Collection<UUID> orNil(Collection<UUID> ids) {
        return ids == null || ids.isEmpty() ? List.of(NIL) : ids;
    }

    private static int clampSize(int size) {
        return Math.max(1, Math.min(size, MAX_PAGE));
    }

    // ============================================================
    // CREATE
    // ============================================================

    @Override
    @Transactional
    public PostResponse createPost(UUID authorId, PostCreateRequest request) {
        List<PostMediaRequest> media =
                request.getMediaList() == null ? List.of() : request.getMediaList();

        boolean hasContent = request.getContent() != null && !request.getContent().isBlank();

        if (!hasContent && media.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        // Kiểm tra TRƯỚC khi lưu: file phải do chính người đăng upload
        validateMedia(media, authorId);

        Post savedPost = postRepository.save(Post.builder()
                .authorId(authorId)
                .content(hasContent ? request.getContent().trim() : null)
                .visibility(request.getVisibility() != null ? request.getVisibility() : PostVisibility.PUBLIC)
                .status(PostStatus.ACTIVE)
                .commentCount(0L)
                .reactionCount(0L)
                .build());

        if (!media.isEmpty()) {
            postMediaRepository.saveAll(IntStream.range(0, media.size())
                    .mapToObj(i -> PostMedia.builder()
                            .postId(savedPost.getId())
                            .fileId(media.get(i).getFileId())
                            .type(media.get(i).getType())
                            .sortOrder(i)
                            .reactionCount(0L)
                            .build())
                    .toList());
        }

        return buildResponses(List.of(savedPost), authorId).get(0);
    }

    // ============================================================
    // READ
    // ============================================================

    @Override
    public PostResponse getPostById(UUID postId, UUID currentUserId) {
        // 404 chung cho "không tồn tại", "đã xóa", "không đủ quyền"
        Post post = postAccessPolicy.requireViewablePost(currentUserId, postId);
        return buildResponses(List.of(post), currentUserId).get(0);
    }

    /** Bảng tin: bài của mình + bạn bè (PUBLIC, FRIENDS) + người mình follow (PUBLIC), trừ người bị chặn. */
    @Override
    public CursorPage<PostResponse> getFeed(UUID me, String cursor, int size) {
        int limit = clampSize(size);
        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);

        Set<UUID> blocked = graphQueryApi.findBlockedUserIds(me);

        List<UUID> friends = graphQueryApi.findFriendIds(me).stream()
                .filter(id -> !blocked.contains(id))
                .toList();

        Set<UUID> friendSet = new HashSet<>(friends);
        List<UUID> following = graphQueryApi.findFollowingIds(me).stream()
                .filter(id -> !blocked.contains(id) && !friendSet.contains(id))
                .toList();

        List<Post> rows = postRepository.findFeedPage(
                PostStatus.ACTIVE, me,
                orNil(friends), FRIEND_LEVELS,
                orNil(following), PostVisibility.PUBLIC,
                orNil(blocked),
                pos.createdAt(), pos.id(),
                PageRequest.of(0, limit + 1)      // lấy dư 1 để biết còn trang sau
        );

        return toCursorPage(rows, limit, me);
    }

    @Override
    public CursorPage<PostResponse> getUserPosts(UUID authorId, UUID me, String cursor, int size) {
        int limit = clampSize(size);
        Set<PostVisibility> levels = postAccessPolicy.visibleLevels(me, authorId);

        if (levels.isEmpty()) {                       // bị chặn
            return new CursorPage<>(List.of(), null, false);
        }

        TimeIdCursor.Position pos = TimeIdCursor.decode(cursor);
        List<Post> rows = postRepository.findUserPostsPage(
                authorId, PostStatus.ACTIVE, levels,
                pos.createdAt(), pos.id(),
                PageRequest.of(0, limit + 1)
        );

        return toCursorPage(rows, limit, me);
    }

    // ============================================================
    // UPDATE
    // ============================================================

    @Override
    @Transactional
    public PostResponse updatePost(UUID postId, UUID me, PostUpdateRequest req) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() == PostStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        if (!post.getAuthorId().equals(me)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        List<PostMediaRequest> media = req.getMediaList() == null ? List.of() : req.getMediaList();
        boolean hasContent = req.getContent() != null && !req.getContent().isBlank();

        if (!hasContent && media.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        validateMedia(media, me);

        post.setContent(hasContent ? req.getContent().trim() : null);
        post.setVisibility(req.getVisibility());

        // So theo fileId: giữ nguyên thì giữ dòng cũ, bị bỏ thì xóa, mới thì thêm
        Map<UUID, PostMedia> existing = postMediaRepository.findByPostIdOrderBySortOrderAsc(postId)
                .stream()
                .collect(Collectors.toMap(PostMedia::getFileId, m -> m, (a, b) -> a));

        Set<UUID> keepIds = media.stream()
                .map(PostMediaRequest::getFileId)
                .collect(Collectors.toSet());

        postMediaRepository.deleteAll(existing.values().stream()
                .filter(m -> !keepIds.contains(m.getFileId()))
                .toList());

        List<PostMedia> ordered = new ArrayList<>();
        for (int i = 0; i < media.size(); i++) {
            PostMediaRequest item = media.get(i);
            PostMedia m = existing.get(item.getFileId());
            if (m == null) {
                m = PostMedia.builder()
                        .postId(postId)
                        .fileId(item.getFileId())
                        .type(item.getType())
                        .reactionCount(0L)
                        .build();
            }
            m.setSortOrder(i);
            ordered.add(m);
        }
        postMediaRepository.saveAll(ordered);

        return buildResponses(List.of(post), me).get(0);
    }

    // ============================================================
    // DELETE (xóa mềm)
    // ============================================================

    @Override
    @Transactional
    public void deletePost(UUID postId, UUID currentUserId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        if (!post.getAuthorId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        if (post.getStatus() == PostStatus.DELETED) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        post.setStatus(PostStatus.DELETED);
    }

    // ============================================================
    // HELPERS
    // ============================================================

    /** Tối đa 10 media; file phải của người đăng; IMAGE/VIDEO phải khớp loại file thật. */
    private void validateMedia(List<PostMediaRequest> media, UUID me) {
        if (media.isEmpty()) {
            return;
        }
        if (media.size() > MAX_MEDIA) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        Map<UUID, FileInfo> files = fileQueryApi.assertOwnedBy(
                media.stream().map(PostMediaRequest::getFileId).toList(), me);

        for (PostMediaRequest m : media) {
            String contentType = files.get(m.getFileId()).contentType();
            boolean ok = switch (m.getType()) {
                case IMAGE -> contentType.startsWith("image/");
                case VIDEO -> contentType.startsWith("video/");
                default -> false;
            };
            if (!ok) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
        }
    }

    private CursorPage<PostResponse> toCursorPage(List<Post> rows, int limit, UUID me) {
        boolean hasNext = rows.size() > limit;
        List<Post> page = hasNext ? rows.subList(0, limit) : rows;

        String next = null;
        if (hasNext) {
            Post last = page.get(page.size() - 1);
            next = TimeIdCursor.encode(last.getCreatedAt(), last.getId());
        }
        return new CursorPage<>(buildResponses(page, me), next, hasNext);
    }

    /** Ghép response theo lô (không N+1): media, tác giả, reaction của mình, top 3 cảm xúc. */
    private List<PostResponse> buildResponses(List<Post> posts, UUID me) {
        if (posts.isEmpty()) {
            return List.of();
        }

        List<UUID> postIds = posts.stream().map(Post::getId).toList();

        Map<UUID, List<PostMedia>> mediaMap = postMediaRepository
                .findByPostIdInOrderByPostIdAscSortOrderAsc(postIds).stream()
                .collect(Collectors.groupingBy(PostMedia::getPostId));

        Map<UUID, UserSummary> authors = userQueryApi.findSummaries(
                posts.stream().map(Post::getAuthorId).distinct().toList());

        Map<UUID, ReactionType> myReactions = me == null
                ? Map.of()
                : postReactionRepository.findByUserIdAndPostIdIn(me, postIds).stream()
                .collect(Collectors.toMap(PostReaction::getPostId, PostReaction::getType));

        Map<UUID, List<ReactionType>> topMap = postReactionCountRepository
                .findPositiveByPostIdIn(postIds).stream()
                .collect(Collectors.groupingBy(
                        c -> c.getId().getPostId(),
                        Collectors.collectingAndThen(Collectors.toList(), list -> list.stream()
                                .sorted(Comparator.comparingLong(PostReactionCount::getReactionCount).reversed())
                                .limit(3)
                                .map(c -> c.getId().getType())
                                .toList())));

        return posts.stream().map(post -> {
            PostResponse r = postMapper.toResponse(
                    post, mediaMap.getOrDefault(post.getId(), List.of()));

            if (r.getMediaList() != null) {
                r.getMediaList().forEach(m -> m.setUrl(fileQueryApi.urlOf(m.getFileId())));
            }

            UserSummary a = authors.get(post.getAuthorId());
            if (a != null) {
                r.setAuthor(PostAuthorResponse.builder()
                        .userId(a.userId())
                        .username(a.username())
                        .fullName(a.fullName())
                        .avatarFileId(a.avatarFileId())
                        .avatarUrl(fileQueryApi.urlOf(a.avatarFileId()))
                        .build());
            }

            r.setCurrentUserReaction(myReactions.get(post.getId()));
            r.setTopReactions(topMap.getOrDefault(post.getId(), List.of()));
            return r;
        }).toList();
    }
}