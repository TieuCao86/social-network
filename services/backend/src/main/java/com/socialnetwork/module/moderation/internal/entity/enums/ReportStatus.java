package com.socialnetwork.module.moderation.internal.entity.enums;

public enum ReportStatus {
    /** Chờ xử lý */
    OPEN,
    /** Admin xác nhận vi phạm và đã xử lý (xoá bài, khoá tài khoản...) */
    RESOLVED,
    /** Admin xem và thấy không vi phạm */
    DISMISSED
}