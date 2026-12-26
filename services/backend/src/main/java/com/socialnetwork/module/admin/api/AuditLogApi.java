package com.socialnetwork.module.admin.api;

import java.util.UUID;

/**
 * Ghi lại thao tác của admin/moderator để truy vết về sau (ai làm gì, với cái gì, lúc nào).
 * Lỗi ghi nhật ký không làm hỏng thao tác chính.
 */
public interface AuditLogApi {

    /**
     * @param actorId    người thực hiện (null nếu là hệ thống)
     * @param action     mã hành động, ví dụ "REPORT_STATUS_CHANGED"
     * @param targetType loại đối tượng, ví dụ "REPORT", "USER", "POST"
     * @param targetId   id đối tượng
     * @param detail     mô tả ngắn (tối đa 1000 ký tự, dài hơn sẽ bị cắt)
     */
    void record(UUID actorId, String action, String targetType, String targetId, String detail);
}
