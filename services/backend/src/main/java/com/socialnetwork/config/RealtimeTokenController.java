package com.socialnetwork.config;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.common.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Web khác tên miền với WebSocket: lấy access token để gửi trong STOMP CONNECT. */
@RestController
@RequiredArgsConstructor
public class RealtimeTokenController {

    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/api/realtime/token")
    public ApiResponse<String> token(@AuthenticationPrincipal CustomUserDetails u) {
        String token = jwtTokenProvider.generateToken(
                u.getUserId(), u.getUsername(), u.getRole(), u.getStatus());
        return ApiResponse.success("Thành công.", token);
    }
}