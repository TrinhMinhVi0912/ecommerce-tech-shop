package com.trinhminhvi.techshop.features.notification.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.features.notification.entity.EmailOutbox;
import com.trinhminhvi.techshop.features.notification.enums.EmailOutboxStatus;
import com.trinhminhvi.techshop.features.notification.enums.EmailTemplateType;
import com.trinhminhvi.techshop.features.notification.repository.EmailOutboxRepository;
import com.trinhminhvi.techshop.features.notification.service.EmailOutboxService;
import com.trinhminhvi.techshop.features.notification.service.EmailSender;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailOutboxServiceImpl implements EmailOutboxService {

    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final int MAX_ERROR_LENGTH = 500;
    private static final int[] BACKOFF_MINUTES = {1, 5, 15};

    private final EmailOutboxRepository outboxRepository;
    private final EmailSender emailSender;

    @Override
    @Transactional
    public EmailOutbox enqueue(
            String eventKey,
            String recipient,
            String subject,
            String htmlBody,
            EmailTemplateType templateType) {
        // Idempotent: duplicate eventKey returns the existing record without re-queuing
        Optional<EmailOutbox> existing = outboxRepository.findByEventKey(eventKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        LocalDateTime now = LocalDateTime.now();
        EmailOutbox outbox = EmailOutbox.builder()
                .eventKey(eventKey)
                .recipient(recipient.trim())
                .subject(subject)
                .body(htmlBody)
                .templateType(templateType)
                .status(EmailOutboxStatus.PENDING)
                .retryCount(0)
                .maxRetries(DEFAULT_MAX_RETRIES)
                .nextRetryAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();
        return outboxRepository.save(outbox);
    }

    @Override
    @Transactional
    public void tryDispatch(EmailOutbox outbox) {
        if (outbox == null || outbox.getStatus() != EmailOutboxStatus.PENDING) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        try {
            emailSender.send(outbox.getRecipient(), outbox.getSubject(), outbox.getBody());
            outbox.setStatus(EmailOutboxStatus.SENT);
            outbox.setSentAt(now);
            outbox.setLastError(null);
            outbox.setNextRetryAt(null);
            outbox.setUpdatedAt(now);
            outboxRepository.save(outbox);
        } catch (Exception ex) {
            // Never throw out so email errors do not roll back business operations (order, reset, etc.).
            int nextRetry = (outbox.getRetryCount() != null ? outbox.getRetryCount() : 0) + 1;
            int maxRetries = outbox.getMaxRetries() != null ? outbox.getMaxRetries() : DEFAULT_MAX_RETRIES;
            outbox.setRetryCount(nextRetry);
            outbox.setLastError(truncate(ex.getMessage()));
            outbox.setUpdatedAt(now);

            if (nextRetry >= maxRetries) {
                outbox.setStatus(EmailOutboxStatus.FAILED);
                outbox.setNextRetryAt(null);
            } else {
                int delayMin = BACKOFF_MINUTES[Math.min(nextRetry - 1, BACKOFF_MINUTES.length - 1)];
                outbox.setNextRetryAt(now.plusMinutes(delayMin));
            }
            outboxRepository.save(outbox);
            log.warn("Email outbox dispatch failed for eventKey={} (attempt {}/{})", outbox.getEventKey(), nextRetry, maxRetries);
        }
    }

    @Override
    @Transactional
    public int processPendingBatch() {
        List<EmailOutbox> ready = outboxRepository.findReadyToSend(EmailOutboxStatus.PENDING, LocalDateTime.now());
        int sentCount = 0;
        for (EmailOutbox outbox : ready) {
            tryDispatch(outbox);
            if (outbox.getStatus() == EmailOutboxStatus.SENT) {
                sentCount++;
            }
        }
        return sentCount;
    }

    private String truncate(String message) {
        if (message == null || message.isBlank()) {
            return "Unknown email error";
        }
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
