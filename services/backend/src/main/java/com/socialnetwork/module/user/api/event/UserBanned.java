package com.socialnetwork.module.user.api.event;

import java.time.Instant;
import java.util.UUID;

/** Tài khoản vừa bị khoá. until = null: vĩnh viễn. */
public record UserBanned(UUID userId, Instant until) {}
