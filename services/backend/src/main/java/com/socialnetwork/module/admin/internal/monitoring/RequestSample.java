package com.socialnetwork.module.admin.internal.monitoring;

import java.time.Instant;
import java.util.UUID;

/** 1 request chậm (SLOW) hoặc lỗi 5xx (ERROR), lưu lại để truy vết */
public record RequestSample(Instant at, String kind, String method, String route, String path,
                            int status, int durationMs, UUID userId) {}
