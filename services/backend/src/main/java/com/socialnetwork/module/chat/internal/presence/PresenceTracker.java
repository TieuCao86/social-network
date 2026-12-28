package com.socialnetwork.module.chat.internal.presence;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Đang hoạt động": đếm số kết nối WebSocket của từng người (mở nhiều tab = nhiều kết nối).
 * Lưu trong RAM; máy chủ khởi động lại thì "hoạt động X phút trước" mất cho tới khi người đó vào lại.
 */
@Component
public class PresenceTracker {

    private final Map<UUID, Integer> connections = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastSeen = new ConcurrentHashMap<>();

    @EventListener
    public void onConnected(SessionConnectedEvent e) {
        userOf(e.getUser()).ifPresent(id -> connections.merge(id, 1, Integer::sum));
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent e) {
        userOf(e.getUser()).ifPresent(id -> {
            connections.computeIfPresent(id, (k, n) -> n <= 1 ? null : n - 1);
            lastSeen.put(id, Instant.now());
        });
    }

    public boolean isOnline(UUID userId) {
        return connections.getOrDefault(userId, 0) > 0;
    }

    public Instant lastSeen(UUID userId) {
        return lastSeen.get(userId);
    }

    private static Optional<UUID> userOf(Principal p) {
        if (p == null) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(p.getName()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
