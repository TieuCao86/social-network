package com.socialnetwork.module.auth.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.auth.internal.service.impl.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth/email-verification")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailVerificationService service;

    public record VerifyRequest(@Pattern(regexp = "\\d{6}", message = "Mã gồm 6 chữ số") String code) {}

    @Operation(summary = "Gửi (lại) mã xác minh tới email của tài khoản đang đăng nhập")
    @PostMapping("/send")
    public ApiResponse<Void> send(@AuthenticationPrincipal CustomUserDetails user) {
        service.send(requireUser(user), false);
        return ApiResponse.success("Đã gửi mã xác minh. Kiểm tra hộp thư (cả mục Spam).", null);
    }

    @Operation(summary = "Nhập mã 6 số để xác minh email")
    @PostMapping("/verify")
    public ApiResponse<Void> verify(@AuthenticationPrincipal CustomUserDetails user,
                                    @Valid @RequestBody VerifyRequest request) {
        service.verify(requireUser(user), request.code());
        return ApiResponse.success("Đã xác minh email.", null);
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return u.getUserId();
    }
}
