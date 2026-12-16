package com.socialnetwork.module.auth.internal.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetMailer {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String from;

    @Value("${app.mail.enabled:true}")
    private boolean enabled;

    @Async
    public void sendOtp(String to, String otp, long ttlMinutes) {
        if (!enabled) {
            // CHỈ DÙNG Ở DEV: in OTP ra console thay vì gửi mail
            log.warn("[DEV] Mail đang tắt. OTP đặt lại mật khẩu của {} là: {} (hiệu lực {} phút)",
                    to, otp, ttlMinutes);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject("Mã OTP đặt lại mật khẩu");
            message.setText("Mã OTP của bạn là: " + otp
                    + "\nMã có hiệu lực trong " + ttlMinutes + " phút."
                    + "\nNếu bạn không yêu cầu, hãy bỏ qua email này.");
            mailSender.send(message);
        } catch (Exception ex) {
            // Không ném lỗi ra ngoài (để không lộ email có tồn tại) và KHÔNG log OTP
            log.error("Gửi OTP thất bại", ex);
        }
    }
}
