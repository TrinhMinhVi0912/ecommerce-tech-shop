package com.trinhminhvi.techshop.features.notification.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;

/**
 * Gmail SMTP email sender (compatible with 2FA App Password via spring.mail.* env vars).
 * Falls back safely to metadata logging when app.mail.enabled=false.
 */
@Slf4j
@Component
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String fromAddress;

    public SmtpEmailSender(
            @Autowired(required = false) JavaMailSender mailSender,
            @Value("${app.mail.enabled:false}") boolean enabled,
            @Value("${app.mail.from:}") String fromAddress,
            @Value("${spring.mail.username:}") String username) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.fromAddress = (fromAddress != null && !fromAddress.isBlank()) ? fromAddress : username;
    }

    @Override
    public void send(String to, String subject, String htmlBody) {
        if (!enabled) {
            // Never log email body to avoid exposing password reset tokens or sensitive order info.
            log.info("Email sending disabled (app.mail.enabled=false). Skipped subject='{}'", subject);
            return;
        }
        if (mailSender == null) {
            throw new IllegalStateException("JavaMailSender bean is not configured.");
        }
        if (fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException("Mail sender address (app.mail.from or spring.mail.username) is missing.");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to send email via SMTP: " + ex.getMessage(), ex);
        }
    }
}
