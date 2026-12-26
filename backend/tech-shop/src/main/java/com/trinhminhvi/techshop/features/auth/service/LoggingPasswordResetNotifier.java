package com.trinhminhvi.techshop.features.auth.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {

    @Override
    public void sendResetLink(String email, String rawToken, LocalDateTime expiresAt) {
        // Never log the raw reset token in production logs.
        log.info("Password reset token generated for recipient expiring at {}", expiresAt);
    }
}
