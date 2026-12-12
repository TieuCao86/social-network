package com.socialnetwork.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.cookie")
public class CookieProperties {

    /**
     * Cờ Secure của cookie access_token. Mặc định true (an toàn);
     * chỉ đặt false khi phát triển cục bộ qua HTTP.
     */
    private boolean secure = true;

    private String sameSite = "Lax";
}