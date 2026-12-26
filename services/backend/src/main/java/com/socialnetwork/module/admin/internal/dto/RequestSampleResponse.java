package com.socialnetwork.module.admin.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record RequestSampleResponse(Instant at, String kind, String method, String route, String path,
                                    int status, int durationMs, UUID userId, String username) {}
