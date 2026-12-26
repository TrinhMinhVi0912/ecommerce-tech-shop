package com.trinhminhvi.techshop.features.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.trinhminhvi.techshop.exception.ApiException;
import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.auth.dto.request.ForgotPasswordRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.ResetPasswordRequest;
import com.trinhminhvi.techshop.features.auth.entity.PasswordResetToken;
import com.trinhminhvi.techshop.features.auth.repository.PasswordResetTokenRepository;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetNotifier;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetRateLimiter;
import com.trinhminhvi.techshop.features.auth.service.impl.PasswordResetServiceImpl;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordResetNotifier notifier;

    private PasswordResetRateLimiter rateLimiter;
    private PasswordResetServiceImpl service;

    @BeforeEach
    void setUp() {
        rateLimiter = new PasswordResetRateLimiter();
        service = new PasswordResetServiceImpl(
                userRepository,
                tokenRepository,
                passwordEncoder,
                rateLimiter,
                notifier
        );
    }

    @Test
    void unknownEmailDoesNotLeakOrCreateToken() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        service.requestPasswordReset(
                ForgotPasswordRequest.builder().email("UNKNOWN@example.com").build(),
                "127.0.0.1"
        );

        verify(tokenRepository, never()).save(any());
        verify(notifier, never()).sendResetLink(any(), any(), any());
    }

    @Test
    void requestStoresHashedTokenAndInvalidatesPreviousTokens() {
        User user = User.builder().userId("u-1").email("a@example.com").enabled(true).build();
        PasswordResetToken oldToken = PasswordResetToken.builder()
                .tokenId(1)
                .user(user)
                .tokenHash("old-hash")
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(userRepository.findByEmail("a@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findAllByUserUserIdAndUsedAtIsNull("u-1")).thenReturn(List.of(oldToken));

        service.requestPasswordReset(
                ForgotPasswordRequest.builder().email("a@example.com").build(),
                "127.0.0.1"
        );

        assertNotNull(oldToken.getUsedAt());
        verify(tokenRepository).saveAll(List.of(oldToken));

        ArgumentCaptor<String> rawCaptor = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(any(), rawCaptor.capture(), any());
        ArgumentCaptor<PasswordResetToken> savedCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(savedCaptor.capture());

        assertNotEquals(rawCaptor.getValue(), savedCaptor.getValue().getTokenHash());
        assertEquals(
                PasswordResetServiceImpl.hashToken(rawCaptor.getValue()),
                savedCaptor.getValue().getTokenHash()
        );
    }

    @Test
    void rateLimiterBlocksFourthRequestWithinWindow() {
        when(userRepository.findByEmail("rate@example.com")).thenReturn(Optional.empty());
        var req = ForgotPasswordRequest.builder().email("rate@example.com").build();

        service.requestPasswordReset(req, "10.0.0.1");
        service.requestPasswordReset(req, "10.0.0.1");
        service.requestPasswordReset(req, "10.0.0.1");

        ApiException ex = assertThrows(ApiException.class, () -> service.requestPasswordReset(req, "10.0.0.1"));
        assertEquals(ErrorCode.TOO_MANY_RESET_REQUESTS, ex.getErrorCode());
    }

    @Test
    void resetPasswordUpdatesHashRevokesSessionsAndMarksTokenUsed() {
        String raw = "valid-raw-token";
        User user = User.builder().userId("u-2").email("b@example.com").password("old-hash").enabled(true).build();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .tokenId(2)
                .user(user)
                .tokenHash(PasswordResetServiceImpl.hashToken(raw))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(tokenRepository.findByTokenHash(PasswordResetServiceImpl.hashToken(raw)))
                .thenReturn(Optional.of(resetToken));
        when(passwordEncoder.matches("NewPass123", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass123")).thenReturn("new-encoded-hash");

        service.resetPassword(ResetPasswordRequest.builder()
                .token(raw)
                .newPassword("NewPass123")
                .confirmPassword("NewPass123")
                .build());

        assertEquals("new-encoded-hash", user.getPassword());
        assertNotNull(user.getPasswordChangedAt());
        assertNotNull(resetToken.getUsedAt());
        verify(userRepository).save(user);
        verify(tokenRepository).save(resetToken);
    }

    @Test
    void rejectsExpiredOrReusedToken() {
        String rawExpired = "expired-token";
        PasswordResetToken expired = PasswordResetToken.builder()
                .tokenHash(PasswordResetServiceImpl.hashToken(rawExpired))
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .build();
        when(tokenRepository.findByTokenHash(PasswordResetServiceImpl.hashToken(rawExpired)))
                .thenReturn(Optional.of(expired));

        BadRequestException ex1 = assertThrows(BadRequestException.class, () -> service.resetPassword(
                ResetPasswordRequest.builder()
                        .token(rawExpired)
                        .newPassword("NewPass123")
                        .confirmPassword("NewPass123")
                        .build()
        ));
        assertEquals(ErrorCode.INVALID_RESET_TOKEN, ex1.getErrorCode());

        String rawUsed = "used-token";
        PasswordResetToken used = PasswordResetToken.builder()
                .tokenHash(PasswordResetServiceImpl.hashToken(rawUsed))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .usedAt(LocalDateTime.now().minusSeconds(10))
                .build();
        when(tokenRepository.findByTokenHash(PasswordResetServiceImpl.hashToken(rawUsed)))
                .thenReturn(Optional.of(used));

        BadRequestException ex2 = assertThrows(BadRequestException.class, () -> service.resetPassword(
                ResetPasswordRequest.builder()
                        .token(rawUsed)
                        .newPassword("NewPass123")
                        .confirmPassword("NewPass123")
                        .build()
        ));
        assertEquals(ErrorCode.INVALID_RESET_TOKEN, ex2.getErrorCode());
    }
}
