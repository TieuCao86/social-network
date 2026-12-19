package com.socialnetwork.module.relationship.api;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Truy vấn chỉ đọc trên đồ thị quan hệ (bạn bè, chặn, follow) cho các module khác.
 */
public interface GraphQueryApi {

    /**
     * Trạng thái friendship giữa hai user, không phân biệt chiều.
     * Rỗng nếu chưa có quan hệ nào.
     */
    Optional<FriendshipStatus> findFriendshipStatus(UUID userA, UUID userB);

    /** Id các bạn bè đã chấp nhận (ACCEPTED) của user. */
    List<UUID> findFriendIds(UUID userId);

    /** Quan hệ đầy đủ nhìn từ phía currentUser (bạn bè, lời mời, chặn, follow). */
    RelationshipStatus getRelationshipStatus(UUID currentUserId, UUID targetUserId);

    SocialStats getSocialStats(UUID userId);

    /** Id những người userId đang follow. */
    List<UUID> findFollowingIds(UUID userId);

    /** Id những người chặn userId hoặc bị userId chặn (hai chiều). */
    Set<UUID> findBlockedUserIds(UUID userId);
}
