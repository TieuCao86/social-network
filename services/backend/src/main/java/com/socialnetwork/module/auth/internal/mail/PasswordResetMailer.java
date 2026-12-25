package com.socialnetwork.module.auth.internal.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Gửi mã OTP đặt lại mật khẩu. Thứ tự ưu tiên:
 * 1. Có BREVO_API_KEY → gửi qua Brevo (dùng trên Render)
 * 2. app.mail.enabled=true → gửi qua SMTP (ví dụ Mailpit khi chạy Docker)
 * 3. Còn lại → chỉ in OTP ra log (dev)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetMailer {

    static final String SUBJECT = "Mã đặt lại mật khẩu ConnectHub";

    private final JavaMailSender mailSender;
    private final BrevoMailClient brevo;

    @Value("${app.mail.from}")
    private String from;

    @Value("${app.mail.enabled:true}")
    private boolean smtpEnabled;

    @Async
    public void sendOtp(String to, String otp, long ttlMinutes) {
        String text = textBody(otp, ttlMinutes);
        try {
            if (brevo.isConfigured()) {
                brevo.send(to, SUBJECT, htmlBody(otp, ttlMinutes), text);
                return;
            }
            if (smtpEnabled) {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(to);
                message.setSubject(SUBJECT);
                message.setText(text);
                mailSender.send(message);
                return;
            }
            // CHỈ DÙNG Ở DEV: in OTP ra console thay vì gửi mail
            log.warn("[DEV] Mail đang tắt. OTP đặt lại mật khẩu của {} là: {} (hiệu lực {} phút)",
                    to, otp, ttlMinutes);
        } catch (Exception ex) {
            // Không ném lỗi ra ngoài (để không lộ email có tồn tại) và KHÔNG log OTP
            log.error("Gửi OTP thất bại: {}", ex.getMessage());
        }
    }

    static String textBody(String otp, long ttlMinutes) {
        return "Mã đặt lại mật khẩu ConnectHub của bạn là: " + otp
                + "\nMã có hiệu lực trong " + ttlMinutes + " phút."
                + "\nNếu bạn không yêu cầu, hãy bỏ qua email này. Mật khẩu của bạn vẫn giữ nguyên.";
    }

    static String htmlBody(String otp, long ttlMinutes) {
        String code = HtmlUtils.htmlEscape(otp);
        return """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:480px;margin:0 auto;padding:24px;color:#1f2937">
                  <h2 style="margin:0 0 12px;color:#0f766e">ConnectHub</h2>
                  <p style="margin:0 0 16px">Dùng mã dưới đây để đặt lại mật khẩu:</p>
                  <p style="margin:0 0 16px;font-size:32px;font-weight:bold;letter-spacing:8px;color:#111827">%s</p>
                  <p style="margin:0 0 8px">Mã có hiệu lực trong %d phút.</p>
                  <p style="margin:0;color:#6b7280;font-size:13px">Nếu bạn không yêu cầu, hãy bỏ qua email này. Mật khẩu của bạn vẫn giữ nguyên.</p>
                </div>
                """.formatted(code, ttlMinutes);
    }
}
