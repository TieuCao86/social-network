package com.socialnetwork.module.post.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.PostMedia;
import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.api.ReactionType;
import com.socialnetwork.module.post.internal.mapper.PostMapper;
import com.socialnetwork.module.post.internal.policy.PostAccessPolicy;
import com.socialnetwork.module.post.internal.repository.PostMediaRepository;
import com.socialnetwork.module.post.internal.repository.PostReactionRepository;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.post.internal.service.PostService;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final PostMediaRepository postMediaRepository;
    private final PostReactionRepository postReactionRepository;
    private final GraphQueryApi graphQueryApi;
    private final UserQueryApi userQueryApi;

    private final PostMapper postMapper;
    private final PostAccessPolicy postAccessPolicy;

    /**
     * Tạo bài viết mới kèm media.
     */
    @Override
    @Transactional
    public PostResponse createPost(
            UUID authorId,
            PostCreateRequest request
    ) {
        boolean hasContent =
                request.getContent() != null
                        && !request.getContent().isBlank();

        boolean hasMedia =
                request.getMediaList() != null
                        && !request.getMediaList().isEmpty();

        if (!hasContent && !hasMedia) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        Post post = Post.builder()
                .authorId(authorId)
                .content(hasContent
                        ? request.getContent().trim()
                        : null)
                .visibility(request.getVisibility())
                .status(PostStatus.ACTIVE)
                .commentCount(0L)
                .reactionCount(0L)
                .build();

        Post savedPost = postRepository.save(post);

        List<PostMedia> savedMediaList = Collections.emptyList();

        if (hasMedia) {
            List<PostMedia> mediaEntities =
                    IntStream.range(0, request.getMediaList().size())
                            .mapToObj(i -> {
                                var item = request.getMediaList().get(i);

                                return PostMedia.builder()
                                        .postId(savedPost.getId())
                                        .fileId(item.getFileId())
                                        .type(item.getType())
                                        .sortOrder(i)
                                        .reactionCount(0L)
                                        .build();
                            })
                            .collect(Collectors.toList());

            savedMediaList = postMediaRepository.saveAll(mediaEntities);
        }

        return postMapper.toResponse(
                savedPost,
                savedMediaList
        );
    }

    /**
     * Lấy chi tiết bài viết.
     */
    @Override
    public PostResponse getPostById(
            UUID postId,
            UUID currentUserId
    ) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() == PostStatus.ACTIVE)
                .orElseThrow(() ->
                        new BusinessException(
                                ErrorCode.RESOURCE_NOT_FOUND
                        )
                );

        // Không đủ quyền xem thì trả 404 (không lộ việc bài viết tồn tại)
        if (!postAccessPolicy.canView(currentUserId, post)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        List<PostMedia> mediaList =
                postMediaRepository
                        .findByPostIdOrderBySortOrderAsc(postId);

        PostResponse response =
                postMapper.toResponse(
                        post,
                        mediaList
                );

        // Lấy reaction của current user
        if (currentUserId != null) {
            postReactionRepository
                    .findByPostIdAndUserId(
                            postId,
                            currentUserId
                    )
                    .ifPresent(reaction ->
                            response.setCurrentUserReaction(
                                    reaction.getType()
                            )
                    );
        }

        return response;
    }

    /**
     * Lấy bài viết của user.
     */
    @Override
    public Page<PostResponse> getUserPosts(
            UUID authorId,
            UUID currentUserId,
            Pageable pageable
    ) {

        // Chỉ lấy các mức visibility mà người xem được phép thấy
        Set<PostVisibility> visibleLevels =
                postAccessPolicy.visibleLevels(currentUserId, authorId);

        if (visibleLevels.isEmpty()) {
            return Page.empty(pageable);
        }

        Page<Post> postsPage =
                postRepository
                        .findByAuthorIdAndStatusAndVisibilityInOrderByCreatedAtDesc(
                                authorId,
                                PostStatus.ACTIVE,
                                visibleLevels,
                                pageable
                        );

        return buildResponsePage(postsPage, currentUserId);
    }

    /**
     * Lấy bảng tin của user gồm bài viết của chính mình và bạn bè.
     */
    @Override
    public Page<PostResponse> getFeed(
            UUID currentUserId,
            Pageable pageable
    ) {
        List<UUID> friendIds =
                graphQueryApi.findFriendIds(currentUserId);

        List<UUID> authorIds = new ArrayList<>(friendIds);

        if (!authorIds.contains(currentUserId)) {
            authorIds.add(currentUserId);
        }

        Page<Post> postsPage = postRepository.findFeedPosts(
                authorIds,
                currentUserId,
                PostStatus.ACTIVE,
                PostVisibility.PRIVATE,
                pageable
        );

        return buildResponsePage(postsPage, currentUserId);
    }

    /**
     * Xóa mềm bài viết.
     */
    @Override
    @Transactional
    public void deletePost(
            UUID postId,
            UUID currentUserId
    ) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() ->
                        new BusinessException(
                                ErrorCode.RESOURCE_NOT_FOUND
                        )
                );

        if (!post.getAuthorId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        if (post.getStatus() == PostStatus.DELETED) {
            throw new BusinessException(
                    ErrorCode.RESOURCE_NOT_FOUND
            );
        }

        post.setStatus(PostStatus.DELETED);
    }

    /**
     * Batch lấy media và chuyển Page<Post> thành Page<PostResponse>.
     */
    private Page<PostResponse> buildResponsePage(
            Page<Post> postsPage,
            UUID currentUserId
    ) {
        if (postsPage.isEmpty()) {
            return Page.empty(postsPage.getPageable());
        }

        List<UUID> postIds = postsPage.getContent()
                .stream()
                .map(Post::getId)
                .toList();

        // =========================
        // 1. Batch lấy media
        // =========================
        List<PostMedia> mediaList =
                postMediaRepository
                        .findByPostIdInOrderByPostIdAscSortOrderAsc(postIds);

        Map<UUID, List<PostMedia>> mediaMap =
                mediaList.stream()
                        .collect(Collectors.groupingBy(
                                PostMedia::getPostId
                        ));

        // =========================
        // 2. Batch lấy author
        // =========================
        List<UUID> authorIds = postsPage.getContent()
                .stream()
                .map(Post::getAuthorId)
                .distinct()
                .toList();

        Map<UUID, UserSummary> userMap =
                userQueryApi.findSummaries(authorIds);

        // =========================
        // 3. Batch lấy reaction
        // của current user
        // =========================
        Map<UUID, ReactionType> reactionMap =
                postReactionRepository
                        .findByUserIdAndPostIdIn(
                                currentUserId,
                                postIds
                        )
                        .stream()
                        .collect(Collectors.toMap(
                                PostReaction::getPostId,
                                PostReaction::getType
                        ));

        // =========================
        // 4. Map Post -> Response
        // =========================
        return postsPage.map(post -> {

            List<PostMedia> postMedia =
                    mediaMap.getOrDefault(
                            post.getId(),
                            Collections.emptyList()
                    );

            PostResponse response =
                    postMapper.toResponse(
                            post,
                            postMedia
                    );

            // Author
            UserSummary author =
                    userMap.get(post.getAuthorId());

            if (author != null) {
                response.setAuthor(
                        postMapper.toAuthorResponse(author)
                );
            }

            // Current user's reaction
            response.setCurrentUserReaction(
                    reactionMap.get(post.getId())
            );

            return response;
        });
    }
}