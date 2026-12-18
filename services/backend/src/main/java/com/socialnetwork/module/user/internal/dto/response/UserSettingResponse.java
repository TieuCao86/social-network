package com.socialnetwork.module.user.internal.dto.response;

public record UserSettingResponse(boolean privateAccount, boolean allowTagging, String language, String theme) {}
