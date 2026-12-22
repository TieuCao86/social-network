package com.socialnetwork.module.notification.realtime;

import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.dto.response.NotificationSocketMessage;
import com.socialnetwork.module.notification.internal.push.ExpoPushSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/** Đẩy WebSocket + Expo push SAU KHI transaction commit (client tải lại sẽ thấy dữ liệu ngay). */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDispatcher {

    public static final String QUEUE = "/queue/notifications";

    private final SimpMessagingTemplate messaging;
    private final ExpoPushSender pushSender;

    public void afterCommit(UUID recipientId, NotificationResponse notification, long unreadCount) {
        runAfterCommit(() -> {
            send(recipientId, new NotificationSocketMessage(notification, unreadCount));
            pushSender.send(recipientId, notification);
        });
    }

    /** Chỉ số chưa đọc đổi (đọc ở tab/thiết bị khác) */
    public void unreadChanged(UUID userId, long unreadCount) {
        runAfterCommit(() -> send(userId, new NotificationSocketMessage(null, unreadCount)));
    }

    private void send(UUID userId, NotificationSocketMessage msg) {
        try {
            messaging.convertAndSendToUser(userId.toString(), QUEUE, msg);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo realtime cho {}: {}", userId, ex.getMessage());
        }
    }

    private static void runAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }
}