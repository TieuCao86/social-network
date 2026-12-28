package com.socialnetwork.module.post.api.event;

import java.util.UUID;

/** Có người vừa chia sẻ bài viết của originalAuthorId thành bài sharePostId. */
public record PostShared(UUID originalPostId, UUID originalAuthorId, UUID sharerId, UUID sharePostId) {}
