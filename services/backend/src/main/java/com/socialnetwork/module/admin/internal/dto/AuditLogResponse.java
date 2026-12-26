package com.socialnetwork.module.admin.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(UUID id, UUID actorId, String actorName, String action,
                               String targetType, String targetId, String detail, Instant createdAt) {}
