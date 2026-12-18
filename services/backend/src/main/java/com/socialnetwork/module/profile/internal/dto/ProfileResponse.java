package com.socialnetwork.module.profile.internal.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProfileResponse {

    private UUID userId;
    private String username;
    private String fullName;

    private String avatarUrl;
    private String coverUrl;

    private String bio;
    private String website;
    private String location;

    /** Chỉ có khi xem hồ sơ của chính mình. */
    private LocalDate birthDate;

    private long friendCount;
    private long followerCount;
    private long followingCount;
    private long postCount;

    /** Đang xem hồ sơ của chính mình. */
    private boolean self;

    /** Quan hệ của người xem với chủ hồ sơ; null khi self. Để client vẽ nút Kết bạn / Theo dõi. */
    private RelationshipStatus relationshipStatus;
}
