package com.socialnetwork.module.auth.internal.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Gửi mail qua Brevo HTTP API (gói free 300 mail/ngày).
 * Dùng HTTP thay SMTP vì Render bản free chặn cổng SMTP.
 * Không có BREVO_API_KEY thì {@link #isConfigured()} = false.
 */
@Component
public class BrevoMailClient {

    static final String URL = "https://api.brevo.com/v3/smtp/email";

    private final RestClient http;
    private final String apiKey;
    private final String fromEmail;
    private final String fromName;

    public BrevoMailClient(
            RestClient.Builder builder,
            @Value("${app.mail.brevo.api-key:}") String apiKey,
            @Value("${app.mail.from}") String fromEmail,
            @Value("${app.mail.from-name:ConnectHub}") String fromName
    ) {
        this.http = builder.build();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.fromEmail = fromEmail;
        this.fromName = fromName;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    /** Ném lỗi nếu Brevo trả 4xx/5xx (ví dụ key sai, người gửi chưa xác minh) */
    public void send(String to, String subject, String html, String text) {
        http.post()
                .uri(URL)
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "sender", Map.of("email", fromEmail, "name", fromName),
                        "to", List.of(Map.of("email", to)),
                        "subject", subject,
                        "htmlContent", html,
                        "textContent", text))
                .retrieve()
                .toBodilessEntity();
    }
}
