package com.socialnetwork.module.user.internal.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class UserSearchResponse {

    private UUID userId;

    private String username;

    private String fullName;

    private UUID avatarFileId;

    /** Tên trạng thái quan hệ (JSON giữ nguyên như khi còn là enum). */
    private String relationshipStatus;
}