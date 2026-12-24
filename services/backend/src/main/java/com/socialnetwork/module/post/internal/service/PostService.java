package com.socialnetwork.module.post.internal.service;

import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.post.internal.dto.request.PostCreateRequest;
import com.socialnetwork.module.post.internal.dto.request.PostUpdateRequest;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;

import java.util.List;
import java.util.UUID;

public interface PostService {

    PostResponse createPost(UUID authorId, PostCreateRequest request);

    PostResponse getPostById(UUID postId, UUID currentUserId);

    CursorPage<PostResponse> getFeed(UUID currentUserId, String cursor, int size);

    CursorPage<PostResponse> getUserPosts(UUID authorId, UUID currentUserId, String cursor, int size);

    PostResponse updatePost(UUID postId, UUID currentUserId, PostUpdateRequest request);

    void deletePost(UUID postId, UUID currentUserId);

    CursorPage<PostResponse> getDiscover(UUID currentUserId, String cursor, int size);

    /** Dựng PostResponse cho danh sách bài (dùng cho trang Đã lưu và tìm kiếm) */
    List<PostResponse> toResponses(List<Post> posts, UUID me);
}