package com.socialnetwork.module.moderation.internal.dto.request;

import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import jakarta.validation.constraints.NotNull;

public record ReportStatusUpdateRequest(
        @NotNull(message = "Thiếu trạng thái")
        ReportStatus status
) {
}