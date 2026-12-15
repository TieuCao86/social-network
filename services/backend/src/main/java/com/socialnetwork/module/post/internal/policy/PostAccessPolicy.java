package com.socialnetwork.module.post.internal.policy;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.internal.repository.PostRepository;
import com.socialnetwork.module.relationship.api.FriendshipStatus;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Quy tắc "ai được xem bài viết nào".
 * {@link #canView} và {@link #visibleLevels} chỉ xét đối tượng xem (không xét
 * trạng thái ACTIVE/DELETED). {@link #requireViewablePost} xét cả hai, dành
 * cho các module khác (comment, reaction) cần "bài này tồn tại và mình được
 * xem" chỉ trong một lời gọi.
 *
 * <pre>
 * Người xem                    PUBLIC   FRIENDS   PRIVATE
 * Chính tác giả                  ✔         ✔         ✔
 * Bạn bè (ACCEPTED)              ✔         ✔         ✘
 * Người lạ / lời mời PENDING     ✔         ✘         ✘
 * Khách chưa đăng nhập (null)    ✔         ✘         ✘
 * Quan hệ BLOCKED (hai chiều)    ✘         ✘         ✘
 * </pre>
 *
 * Mọi quyết định đều đi qua {@link #visibleLevels(UUID, UUID)} để bài viết
 * đơn lẻ ({@link #canView}) và danh sách bài viết luôn nhất quán.
 */
@Component
@RequiredArgsConstructor
public class PostAccessPolicy {

    private final GraphQueryApi graphQueryApi;
    private final PostRepository postRepository;

    /**
     * Lấy bài viết mà viewer được phép xem, nếu không thì ném
     * RESOURCE_NOT_FOUND (404). Dùng chung một lỗi cho "không tồn tại",
     * "đã xóa" và "không đủ quyền" để không lộ việc bài viết có tồn tại.
     *
     * @param viewerId id người xem, null nếu chưa đăng nhập
     */
    public Post requireViewablePost(UUID viewerId, UUID postId) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() == PostStatus.ACTIVE)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
                );

        if (!canView(viewerId, post)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        return post;
    }

    /**
     * @param viewerId id người xem, null nếu chưa đăng nhập
     */
    public boolean canView(UUID viewerId, Post post) {
        if (post == null) {
            return false;
        }
        return visibleLevels(viewerId, post.getAuthorId())
                .contains(post.getVisibility());
    }

    /**
     * Các mức visibility mà viewer được xem trong bài viết của author.
     * Dùng cho truy vấn danh sách để lọc ngay ở DB, tra quan hệ một lần
     * cho cả trang thay vì một lần cho mỗi bài.
     *
     * @param viewerId id người xem, null nếu chưa đăng nhập
     */
    public Set<PostVisibility> visibleLevels(UUID viewerId, UUID authorId) {

        if (viewerId == null) {
            return EnumSet.of(PostVisibility.PUBLIC);
        }

        if (viewerId.equals(authorId)) {
            return EnumSet.allOf(PostVisibility.class);
        }

        Optional<FriendshipStatus> relationship =
                graphQueryApi.findFriendshipStatus(viewerId, authorId);

        if (relationship.isEmpty()) {
            return EnumSet.of(PostVisibility.PUBLIC);
        }

        return switch (relationship.get()) {
            case ACCEPTED -> EnumSet.of(
                    PostVisibility.PUBLIC,
                    PostVisibility.FRIENDS
            );
            case BLOCKED -> EnumSet.noneOf(PostVisibility.class);
            case PENDING -> EnumSet.of(PostVisibility.PUBLIC);
        };
    }
}
