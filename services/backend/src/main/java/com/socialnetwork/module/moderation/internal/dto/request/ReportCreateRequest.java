package com.socialnetwork.module.moderation.internal.dto.request;

import com.socialnetwork.module.moderation.internal.entity.enums.ReportReason;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ReportCreateRequest(
        @NotNull(message = "Thiếu loại nội dung bị báo cáo")
        ReportTargetType targetType,

        @NotNull(message = "Thiếu nội dung bị báo cáo")
        UUID targetId,

        @NotNull(message = "Vui lòng chọn lý do báo cáo")
        ReportReason reason,

        @Size(max = 500, message = "Mô tả tối đa 500 ký tự")
        String details
) {
}