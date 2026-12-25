package com.socialnetwork.module.auth.internal.mail;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetMailerTest {

    @Mock JavaMailSender mailSender;
    @Mock BrevoMailClient brevo;

    @InjectMocks PasswordResetMailer mailer;

    @Test
    void usesBrevoWhenConfigured() {
        ReflectionTestUtils.setField(mailer, "smtpEnabled", true);
        when(brevo.isConfigured()).thenReturn(true);

        mailer.sendOtp("a@b.com", "123456", 10);

        verify(brevo).send(eq("a@b.com"), eq(PasswordResetMailer.SUBJECT), contains("123456"), contains("123456"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void fallsBackToSmtp() {
        ReflectionTestUtils.setField(mailer, "smtpEnabled", true);
        ReflectionTestUtils.setField(mailer, "from", "no-reply@x.com");
        when(brevo.isConfigured()).thenReturn(false);

        mailer.sendOtp("a@b.com", "123456", 10);

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsNothingWhenMailDisabled() {
        ReflectionTestUtils.setField(mailer, "smtpEnabled", false);
        when(brevo.isConfigured()).thenReturn(false);

        mailer.sendOtp("a@b.com", "123456", 10);

        verifyNoInteractions(mailSender);
        verify(brevo, never()).send(any(), any(), any(), any());
    }

    @Test
    void brevoErrorIsSwallowed() {
        when(brevo.isConfigured()).thenReturn(true);
        doThrow(new RuntimeException("401")).when(brevo).send(any(), any(), any(), any());

        mailer.sendOtp("a@b.com", "123456", 10); // không ném lỗi ra ngoài
    }

    @Test
    void htmlEscapesCode() {
        assertThat(PasswordResetMailer.htmlBody("<b>", 10)).contains("&lt;b&gt;").doesNotContain("<b>");
    }
}
