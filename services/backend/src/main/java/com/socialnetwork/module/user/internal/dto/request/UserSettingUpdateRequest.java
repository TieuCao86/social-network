package com.socialnetwork.module.user.internal.dto.request;

public record UserSettingUpdateRequest(Boolean privateAccount, Boolean allowTagging, String language, String theme) {}
