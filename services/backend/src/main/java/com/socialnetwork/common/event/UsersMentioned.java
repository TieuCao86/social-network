package com.socialnetwork.common.event;

import java.util.Set;
import java.util.UUID;

/**
 * Có người được gắn thẻ (@username) trong bài viết hoặc bình luận.
 * Phát từ module post / comment; module notification gửi thông báo.
 *
 * @param commentId null nếu gắn thẻ trong bài viết
 * @param usernames username (chữ thường) xuất hiện sau dấu @
 */
public record UsersMentioned(UUID actorId, UUID postId, UUID commentId, Set<String> usernames) {}
