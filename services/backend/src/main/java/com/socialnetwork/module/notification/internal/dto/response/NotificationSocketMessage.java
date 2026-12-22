package com.socialnetwork.module.notification.internal.dto.response;

/**
 * Gói đẩy qua /user/queue/notifications.
 * notification = null: chỉ báo số chưa đọc thay đổi (đọc ở tab/thiết bị khác).
 */
public record NotificationSocketMessage(NotificationResponse notification, long unreadCount) {
}