package com.socialnetwork.module.post.internal.service;

import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;

import java.util.UUID;

/** Lưu bài và tìm bài */
public interface PostLibraryService {

    void save(UUID me, UUID postId);

    void unsave(UUID me, UUID postId);

    CursorPage<PostResponse> getSaved(UUID me, String cursor, int size);

    /** cursor là offset dạng chuỗi ("20"); trang đầu bỏ trống */
    CursorPage<PostResponse> search(UUID me, String q, String cursor, int size);
}
