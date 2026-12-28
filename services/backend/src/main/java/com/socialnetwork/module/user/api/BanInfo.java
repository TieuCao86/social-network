package com.socialnetwork.module.user.api;

import java.time.Instant;

/** Thông tin khoá tài khoản. until = null nghĩa là khoá vĩnh viễn. */
public record BanInfo(Instant until, String reason) {}
