package com.socialnetwork.module.user.internal.dto.request;

import jakarta.validation.constraints.Pattern;

/** PATCH: field null = giữ nguyên */
public record UserSettingUpdateRequest(
        Boolean privateAccount,
        Boolean allowTagging,
        @Pattern(regexp = "vi|en", message = "Ngôn ngữ chỉ nhận vi hoặc en")
        String language,
        @Pattern(regexp = "LIGHT|DARK|SYSTEM", message = "Giao diện chỉ nhận LIGHT, DARK hoặc SYSTEM")
        String theme,
        @Pattern(regexp = "EVERYONE|FRIENDS|NOBODY", message = "Chỉ nhận EVERYONE, FRIENDS hoặc NOBODY")
        String messagePrivacy,
        Boolean searchable,
        Boolean notifyReactions,
        Boolean notifyComments,
        Boolean notifyFriendRequests,
        Boolean notifyFollowers,
        Boolean notifyMentions,
        Boolean notifyShares
) {}
