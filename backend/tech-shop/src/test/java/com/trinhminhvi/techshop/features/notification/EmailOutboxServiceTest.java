package com.trinhminhvi.techshop.features.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.notification.entity.EmailOutbox;
import com.trinhminhvi.techshop.features.notification.enums.EmailOutboxStatus;
import com.trinhminhvi.techshop.features.notification.enums.EmailTemplateType;
import com.trinhminhvi.techshop.features.notification.repository.EmailOutboxRepository;
import com.trinhminhvi.techshop.features.notification.service.EmailSender;
import com.trinhminhvi.techshop.features.notification.service.EmailTemplateBuilder;
import com.trinhminhvi.techshop.features.notification.service.impl.EmailOutboxServiceImpl;

@ExtendWith(MockitoExtension.class)
class EmailOutboxServiceTest {

    @Mock
    private EmailOutboxRepository outboxRepository;

    @Mock
    private EmailSender emailSender;

    @InjectMocks
    private EmailOutboxServiceImpl service;

    @Test
    void enqueueIsIdempotentByEventKey() {
        EmailOutbox existing = EmailOutbox.builder()
                .emailId(1)
                .eventKey("order-confirm:ord-1")
                .status(EmailOutboxStatus.SENT)
                .build();
        when(outboxRepository.findByEventKey("order-confirm:ord-1"))
                .thenReturn(Optional.of(existing));

        EmailOutbox result = service.enqueue(
                "order-confirm:ord-1",
                "u@example.com",
                "Subject",
                "<p>Hi</p>",
                EmailTemplateType.ORDER_CONFIRMATION
        );

        assertEquals(1, result.getEmailId());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void dispatchSuccessMarksSent() {
        EmailOutbox outbox = EmailOutbox.builder()
                .emailId(2)
                .eventKey("evt-ok")
                .recipient("u@example.com")
                .subject("Hello")
                .body("<p>Body</p>")
                .status(EmailOutboxStatus.PENDING)
                .retryCount(0)
                .maxRetries(3)
                .build();

        service.tryDispatch(outbox);

        assertEquals(EmailOutboxStatus.SENT, outbox.getStatus());
        assertNotNull(outbox.getSentAt());
        assertNull(outbox.getLastError());
        verify(emailSender).send("u@example.com", "Hello", "<p>Body</p>");
        verify(outboxRepository).save(outbox);
    }

    @Test
    void dispatchFailureSchedulesRetryAndNeverThrows() {
        EmailOutbox outbox = EmailOutbox.builder()
                .emailId(3)
                .eventKey("evt-retry")
                .recipient("u@example.com")
                .subject("Hello")
                .body("<p>Body</p>")
                .status(EmailOutboxStatus.PENDING)
                .retryCount(0)
                .maxRetries(3)
                .build();
        doThrow(new RuntimeException("SMTP timeout")).when(emailSender).send(any(), any(), any());

        service.tryDispatch(outbox);

        assertEquals(EmailOutboxStatus.PENDING, outbox.getStatus());
        assertEquals(1, outbox.getRetryCount());
        assertNotNull(outbox.getNextRetryAt());
        assertTrue(outbox.getLastError().contains("SMTP timeout"));
        verify(outboxRepository).save(outbox);
    }

    @Test
    void dispatchMarksFailedWhenMaxRetriesReached() {
        EmailOutbox outbox = EmailOutbox.builder()
                .emailId(4)
                .eventKey("evt-fail")
                .recipient("u@example.com")
                .subject("Hello")
                .body("<p>Body</p>")
                .status(EmailOutboxStatus.PENDING)
                .retryCount(2)
                .maxRetries(3)
                .build();
        doThrow(new RuntimeException("Auth failed")).when(emailSender).send(any(), any(), any());

        service.tryDispatch(outbox);

        assertEquals(EmailOutboxStatus.FAILED, outbox.getStatus());
        assertEquals(3, outbox.getRetryCount());
        assertNull(outbox.getNextRetryAt());
    }

    @Test
    void templatesBuildPasswordResetAndOrderConfirmation() {
        EmailTemplateBuilder builder = new EmailTemplateBuilder("https://shop.example.com/");
        var reset = builder.buildPasswordReset("abc123", LocalDateTime.of(2026, 12, 26, 21, 0));
        assertTrue(reset.htmlBody().contains("https://shop.example.com/reset-password?token=abc123"));
        assertTrue(reset.htmlBody().contains("21:00 26/12/2026"));

        var order = builder.buildOrderConfirmation("ORD-99", BigDecimal.valueOf(15_990_000));
        assertTrue(order.subject().contains("ORD-99"));
        assertTrue(order.htmlBody().contains("15.990.000"));
    }
}
