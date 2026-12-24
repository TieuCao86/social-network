package com.socialnetwork.module.moderation.internal.dto.response;

import com.socialnetwork.module.moderation.internal.entity.Report;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportReason;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportTargetType;

import java.time.Instant;
import java.util.UUID;

public record ReportResponse(
        UUID reportId,
        UUID reporterId,
        ReportTargetType targetType,
        UUID targetId,
        UUID targetOwnerId,
        ReportReason reason,
        String details,
        ReportStatus status,
        Instant createdAt,
        Instant handledAt
) {
    public static ReportResponse from(Report r) {
        return new ReportResponse(
                r.getId(), r.getReporterId(), r.getTargetType(), r.getTargetId(), r.getTargetOwnerId(),
                r.getReason(), r.getDetails(), r.getStatus(), r.getCreatedAt(), r.getHandledAt());
    }
}