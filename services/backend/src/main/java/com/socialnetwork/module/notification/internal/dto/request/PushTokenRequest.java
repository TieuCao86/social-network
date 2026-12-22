package com.socialnetwork.module.notification.internal.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PushTokenRequest(
        @NotBlank @Size(max = 255)
        @Pattern(regexp = "^Expo(nent)?PushToken\\[.+]$", message = "Expo push token không hợp lệ")
        String token,

        @NotBlank
        @Pattern(regexp = "ios|android", message = "platform phải là ios hoặc android")
        String platform
) {
}