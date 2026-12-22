package com.socialnetwork.module.notification.internal.service;

import com.socialnetwork.common.pagination.CursorPage;
import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.entity.NotificationType;

import java.util.UUID;

public interface NotificationService {

    /** Tạo (hoặc gom) thông báo rồi đẩy realtime + push sau khi commit. Bỏ qua nếu tự gây ra hoặc đang chặn nhau. */
    void notify(UUID recipientId, UUID actorId, NotificationType type, UUID referenceId);

    CursorPage<NotificationResponse> getNotifications(UUID me, String cursor, int size);

    long getUnreadCount(UUID me);

    void markAsRead(UUID me, UUID notificationId);

    int markAllAsRead(UUID me);

    void removeBetween(UUID a, UUID b);
}