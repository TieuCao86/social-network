package com.socialnetwork.module.moderation.internal.service;

import com.socialnetwork.module.moderation.internal.dto.request.ReportCreateRequest;
import com.socialnetwork.module.moderation.internal.dto.response.ReportResponse;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ReportService {

    /** Gửi báo cáo. Báo cáo lại cùng nội dung: coi như thành công, không tạo bản trùng. */
    void create(UUID reporterId, ReportCreateRequest request);

    /** Admin: danh sách báo cáo theo trạng thái, mới nhất trước */
    Page<ReportResponse> list(ReportStatus status, Pageable pageable);

    /** Admin: đánh dấu đã xử lý / bỏ qua */
    ReportResponse updateStatus(UUID reportId, UUID adminId, ReportStatus status);
}