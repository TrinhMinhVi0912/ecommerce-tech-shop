package com.trinhminhvi.techshop.features.auth.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.auth.dto.request.ForgotPasswordRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.ResetPasswordRequest;
import com.trinhminhvi.techshop.features.auth.entity.PasswordResetToken;
import com.trinhminhvi.techshop.features.auth.repository.PasswordResetTokenRepository;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetNotifier;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetRateLimiter;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetService;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

    public static final int TOKEN_TTL_MINUTES = 15;
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetRateLimiter rateLimiter;
    private final PasswordResetNotifier notifier;

    @Override
    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request, String clientIp) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        rateLimiter.checkAndRecord(normalizedEmail, clientIp);

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            // Do not leak whether the email is registered.
            return;
        }

        User user = userOpt.get();
        if (!user.isEnabled()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        // Invalidate any previously unused tokens for this user
        List<PasswordResetToken> activeTokens = tokenRepository.findAllByUserUserIdAndUsedAtIsNull(user.getUserId());
        for (PasswordResetToken active : activeTokens) {
            active.setUsedAt(now);
        }
        if (!activeTokens.isEmpty()) {
            tokenRepository.saveAll(activeTokens);
        }

        String rawToken = generateRawToken();
        String tokenHash = hashToken(rawToken);
        LocalDateTime expiresAt = now.plusMinutes(TOKEN_TTL_MINUTES);

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .createdAt(now)
                .build();
        tokenRepository.save(resetToken);

        notifier.sendResetLink(user.getEmail(), rawToken, expiresAt);
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException(ErrorCode.CONFIRM_PASSWORD_DONT_MATCH);
        }

        String tokenHash = hashToken(request.getToken().trim());
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException(ErrorCode.INVALID_RESET_TOKEN));

        LocalDateTime now = LocalDateTime.now();
        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now)) {
            throw new BadRequestException(ErrorCode.INVALID_RESET_TOKEN);
        }

        User user = resetToken.getUser();
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BadRequestException(ErrorCode.NEW_PASSWORD_MUST_BE_DIFFERENT_FROM_CURRENT_PASSWORD);
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        // Revoke all previously issued JWTs
        user.setPasswordChangedAt(now);
        userRepository.save(user);

        resetToken.setUsedAt(now);
        tokenRepository.save(resetToken);
    }

    public static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
