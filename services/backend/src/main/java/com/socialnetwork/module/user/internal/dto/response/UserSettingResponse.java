package com.socialnetwork.module.user.internal.dto.response;

public record UserSettingResponse(
        boolean privateAccount,
        boolean allowTagging,
        String language,
        String theme,
        String messagePrivacy,
        boolean searchable,
        boolean notifyReactions,
        boolean notifyComments,
        boolean notifyFriendRequests,
        boolean notifyFollowers,
        boolean notifyMentions,
        boolean notifyShares
) {}
