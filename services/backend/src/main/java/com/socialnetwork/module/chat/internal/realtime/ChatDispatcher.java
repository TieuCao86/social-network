package com.socialnetwork.module.chat.internal.realtime;

import com.socialnetwork.module.chat.internal.dto.response.ChatSocketMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/** Gửi gói tin chat tới /user/{id}/queue/messages. Lỗi gửi chỉ ghi log, không làm hỏng request. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatDispatcher {

    public static final String QUEUE = "/queue/messages";

    private final SimpMessagingTemplate messaging;

    /** Gửi sau khi transaction commit (để client tải lại không bị thiếu tin) */
    public void afterCommit(ChatSocketMessage msg, UUID... recipients) {
        Runnable task = () -> {
            for (UUID r : recipients) {
                send(r, msg);
            }
        };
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

    public void send(UUID userId, ChatSocketMessage msg) {
        try {
            messaging.convertAndSendToUser(userId.toString(), QUEUE, msg);
        } catch (Exception ex) {
            log.warn("Không gửi được tin chat realtime cho {}: {}", userId, ex.getMessage());
        }
    }
}
