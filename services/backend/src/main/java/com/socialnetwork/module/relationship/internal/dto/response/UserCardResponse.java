package com.socialnetwork.module.relationship.internal.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** 1 dòng trong danh sách bạn bè / lời mời / follower / gợi ý / chặn */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserCardResponse {
    private UUID userId;
    private String username;
    private String fullName;
    private String avatarUrl;
    private long mutualFriendCount;
    /** Thời điểm kết bạn / gửi lời mời / follow / chặn */
    private Instant since;
}