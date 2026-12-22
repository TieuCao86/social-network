package com.socialnetwork.module.notification.internal.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gửi push qua Expo Push API. Lỗi chỉ ghi log, không làm hỏng luồng thông báo. */
@Slf4j
@Component
public class ExpoPushSender {

    private static final String EXPO_URL = "https://exp.host/--/api/v2/push/send";

    private final DeviceTokenRepository tokens;
    private final RestClient http;
    private final boolean enabled;

    public ExpoPushSender(
            DeviceTokenRepository tokens,
            RestClient.Builder builder,
            @Value("${app.push.expo.enabled:true}") boolean enabled
    ) {
        this.tokens = tokens;
        this.http = builder.build();
        this.enabled = enabled;
    }

    public void send(UUID userId, NotificationResponse n) {
        if (!enabled) {
            return;
        }
        List<DeviceToken> devices = tokens.findByUserId(userId);
        if (devices.isEmpty()) {
            return;
        }

        List<Map<String, Object>> messages = devices.stream()
                .map(d -> Map.<String, Object>of(
                        "to", d.getToken(),
                        "title", "ConnectHub",
                        "body", n.getContent(),
                        "sound", "default",
                        "data", Map.of("url", deepLink(n), "notificationId", n.getId().toString())))
                .toList();

        try {
            JsonNode res = http.post()
                    .uri(EXPO_URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(messages)
                    .retrieve()
                    .body(JsonNode.class);

            // Thiết bị đã gỡ app / thu hồi quyền → token chết → xoá
            JsonNode tickets = res == null ? null : res.get("data");
            if (tickets != null && tickets.isArray()) {
                for (int i = 0; i < tickets.size() && i < devices.size(); i++) {
                    JsonNode t = tickets.get(i);
                    if ("error".equals(t.path("status").asText())
                            && "DeviceNotRegistered".equals(t.path("details").path("error").asText())) {
                        tokens.delete(devices.get(i));
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Gửi Expo push thất bại cho {}: {}", userId, ex.getMessage());
        }
    }

    /** Đường dẫn Expo Router mà app mở khi bấm vào push */
    static String deepLink(NotificationResponse n) {
        return n.getType().targetsProfile()
                ? "/user/" + n.getReferenceId()
                : "/post/" + n.getReferenceId();
    }
}