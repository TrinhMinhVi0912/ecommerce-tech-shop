package com.trinhminhvi.techshop.features.notification.service;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.trinhminhvi.techshop.features.auth.service.PasswordResetNotifier;
import com.trinhminhvi.techshop.features.notification.entity.EmailOutbox;
import com.trinhminhvi.techshop.features.notification.enums.EmailTemplateType;

import lombok.RequiredArgsConstructor;

/**
 * Primary PasswordResetNotifier backed by EmailOutbox + Gmail SMTP adapter.
 * Failure to deliver immediately leaves the email in outbox for retry without failing the request.
 */
@Primary
@Component
@RequiredArgsConstructor
public class OutboxPasswordResetNotifier implements PasswordResetNotifier {

    private final EmailTemplateBuilder templateBuilder;
    private final EmailOutboxService outboxService;

    @Override
    public void sendResetLink(String email, String rawToken, LocalDateTime expiresAt) {
        EmailTemplateBuilder.EmailContent content = templateBuilder.buildPasswordReset(rawToken, expiresAt);
        String eventKey = "password-reset:" + UUID.randomUUID();
        EmailOutbox outbox = outboxService.enqueue(
                eventKey,
                email,
                content.subject(),
                content.htmlBody(),
                EmailTemplateType.PASSWORD_RESET
        );
        outboxService.tryDispatch(outbox);
    }
}
