package com.trinhminhvi.techshop.features.auth.service;

import java.time.LocalDateTime;

/**
 * Sends password reset instructions. Default implementation logs metadata only;
 * replace with transactional email adapter in Task 36.
 */
public interface PasswordResetNotifier {
    void sendResetLink(String email, String rawToken, LocalDateTime expiresAt);
}
